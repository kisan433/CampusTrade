import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 并发一致性测试：同一资源在并发请求下必须只有一个成功。
 *
 * 用真实 HTTP 请求打运行中的后端（不 mock），覆盖四处依赖"条件更新 / 唯一约束"的关键路径：
 *   1. 多个管理员同时审核同一件待审核商品
 *   2. 同一用户同时重复收藏同一商品
 *   3. 交易双方同时接受同一份方案（会同时触发商品预约）
 *   4. 同一买家同时重复对同一商品发起交易
 *
 * 运行前提：后端已在 localhost:8080 运行，数据库中有至少一件待审核商品与一件他人的在售商品。
 * 注意 POST /api/trades 有 30 次/分钟的限流，短时间内反复重跑本脚本可能触发 429。
 * 运行方式见 perf/README.md。
 */
public class ConcurrencyCheck {

    private static final String BASE = "http://localhost:8080";
    private static final int THREADS = 20;
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .executor(Executors.newFixedThreadPool(THREADS * 2))
            .build();
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static String adminToken;
    private static String sellerToken;   // studentA (id=2)
    private static String buyerToken;    // studentB (id=3)

    /** 仅用于还原测试期间改动的数据，通过命令行参数传入 */
    private static String dbPassword;

    public static void main(String[] args) throws Exception {
        dbPassword = args[0];
        adminToken = login("admin", "admin123");
        sellerToken = login("studentA", "admin123");
        buyerToken = login("studentB", "admin123");

        int failures = 0;
        failures += scenario("并发审核同一商品", ConcurrencyCheck::concurrentAudit);
        failures += scenario("同一用户并发重复收藏", ConcurrencyCheck::concurrentFavorite);
        failures += scenario("并发接受同一方案", ConcurrencyCheck::concurrentAcceptProposal);
        failures += scenario("同一买家并发重复发起交易", ConcurrencyCheck::concurrentCreateTrade);

        System.out.println();
        System.out.println(failures == 0 ? "全部并发场景通过" : ("存在 " + failures + " 个场景未通过"));
        // HttpClient 用了自定义线程池（非守护线程），显式退出避免进程挂住
        System.exit(failures);
    }

    private interface Scenario {
        String run() throws Exception;
    }

    private static int scenario(String name, Scenario scenario) {
        try {
            String detail = scenario.run();
            System.out.println("[通过] " + name + " -> " + detail);
            return 0;
        } catch (AssertionError e) {
            System.out.println("[失败] " + name + " -> " + e.getMessage());
            return 1;
        } catch (Exception e) {
            System.out.println("[异常] " + name + " -> " + e);
            return 1;
        }
    }

    /** 场景 1：20 个并发审核请求打同一件待审核商品，应只有 1 次成功 */
    private static String concurrentAudit() throws Exception {
        long productId = firstProductId("PENDING");
        List<HttpResponse<String>> responses =
                fireInParallel(THREADS, () -> post("/api/admin/products/" + productId + "/audit",
                        adminToken, "{\"approved\":true}"));

        long ok = countStatus(responses, 200);
        long conflict = countStatus(responses, 400);
        require(ok == 1, "成功次数应为 1，实际 " + ok);
        require(conflict == THREADS - 1, "其余应为 400（状态已变更），实际 " + conflict);

        // 还原成待审核，避免污染演示数据
        executeUpdate("UPDATE product SET status = 'PENDING' WHERE id = " + productId);
        return "商品 " + productId + " 20 并发审核 -> 成功 " + ok + " 次，失败 " + conflict + " 次，已还原为待审核";
    }

    /** 场景 2：同一用户 20 次并发收藏同一商品，唯一约束应只放行 1 次 */
    private static String concurrentFavorite() throws Exception {
        long productId = firstProductIdNotOwnedBy("ON_SALE", 3L);
        List<HttpResponse<String>> responses =
                fireInParallel(THREADS, () -> post("/api/favorites/" + productId, buyerToken, null));

        long ok = countStatus(responses, 200);
        require(ok == 1, "成功次数应为 1，实际 " + ok);
        require(countStatus(responses, 400) == THREADS - 1, "其余应为 400（已收藏）");

        // 清理：取消这次收藏
        send("DELETE", "/api/favorites/" + productId, buyerToken, null);
        return "商品 " + productId + " 20 并发收藏 -> 成功 " + ok + " 次，其余被唯一约束拦下，已清理";
    }

    /** 场景 3：双方同时接受同一份方案（会同时尝试把商品置为已预约），应只有 1 次成功 */
    private static String concurrentAcceptProposal() throws Exception {
        long productId = firstProductIdNotOwnedBy("ON_SALE", 3L);
        String body = MAPPER.writeValueAsString(Map.of(
                "productId", productId,
                "proposal", Map.of(
                        "price", 100,
                        "tradeDate", LocalDate.now().plusDays(2).toString(),
                        "tradeTimeStart", "18:00:00",
                        "campusLocationId", 1,
                        "message", "并发测试")));

        String created = send("POST", "/api/trades", buyerToken, body).body();
        long tradeId = MAPPER.readTree(created).path("data").asLong();
        String detail = send("GET", "/api/trades/" + tradeId, buyerToken, null).body();
        JsonNode proposals = MAPPER.readTree(detail).path("data").path("proposals");
        long proposalId = proposals.get(0).path("id").asLong();

        List<HttpResponse<String>> responses = fireInParallel(THREADS,
                () -> post("/api/trades/" + tradeId + "/proposals/" + proposalId + "/accept", sellerToken, null));

        long ok = countStatus(responses, 200);
        require(ok == 1, "成功次数应为 1，实际 " + ok);

        // 清理：取消交易，商品回到在售
        send("POST", "/api/trades/" + tradeId + "/cancel", sellerToken, "{\"reason\":\"并发测试清理\"}");
        return "交易 " + tradeId + " 的同一方案 20 并发接受 -> 成功 " + ok + " 次，其余被状态机拦下，交易已取消";
    }

    /**
     * 场景 4：同一买家 20 并发对同一商品发起交易。
     *
     * createTrade 里的 requireTradable / requireNoOngoingTrade 都是"先查后写"，
     * 并发下两个请求可以同时通过，所以真正的不变量由数据库的 uk_active_trade
     * （进行中交易唯一，终态取 NULL）兜住，库中只应留下一条进行中的交易。
     */
    private static String concurrentCreateTrade() throws Exception {
        long productId = firstProductIdWithoutActiveTradeFor(3L);
        String body = MAPPER.writeValueAsString(Map.of(
                "productId", productId,
                "proposal", Map.of(
                        "price", 100,
                        "tradeDate", LocalDate.now().plusDays(2).toString(),
                        "tradeTimeStart", "18:00:00",
                        "campusLocationId", 1,
                        "message", "并发发起测试")));

        List<HttpResponse<String>> responses =
                fireInParallel(THREADS, () -> post("/api/trades", buyerToken, body));

        long ok = countStatus(responses, 200);
        require(ok == 1, "成功次数应为 1，实际 " + ok);
        require(countStatus(responses, 400) == THREADS - 1, "其余应为 400（已存在进行中的交易）");

        int active = queryInt("SELECT COUNT(*) FROM trade WHERE product_id = " + productId
                + " AND buyer_id = 3 AND status NOT IN "
                + "('COMPLETED','CANCELLED','EXPIRED','REJECTED')");
        require(active == 1, "库中进行中的交易应只有 1 条，实际 " + active);

        // 清理：取消交易使其进入终态（active_key 变 NULL），脚本可重复运行
        long tradeId = queryLong("SELECT id FROM trade WHERE product_id = " + productId
                + " AND buyer_id = 3 ORDER BY id DESC LIMIT 1");
        send("POST", "/api/trades/" + tradeId + "/cancel", buyerToken, null);
        return "商品 " + productId + " 20 并发发起交易 -> 成功 " + ok
                + " 次，库中仅 " + active + " 条进行中交易，已取消清理";
    }

    // ---------------- 工具方法 ----------------

    private static List<HttpResponse<String>> fireInParallel(int threads, HttpCall call) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<HttpResponse<String>>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                start.await();
                return call.invoke();
            }));
        }
        start.countDown();
        List<HttpResponse<String>> responses = new ArrayList<>();
        for (Future<HttpResponse<String>> future : futures) {
            responses.add(future.get());
        }
        pool.shutdown();
        return responses;
    }

    private interface HttpCall {
        HttpResponse<String> invoke() throws Exception;
    }

    private static long countStatus(List<HttpResponse<String>> responses, int status) {
        AtomicInteger counter = new AtomicInteger();
        responses.stream().filter(r -> r.statusCode() == status).forEach(r -> counter.incrementAndGet());
        return counter.get();
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static String login(String username, String password) throws Exception {
        String body = "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
        String json = send("POST", "/api/auth/login", null, body).body();
        return MAPPER.readTree(json).path("data").path("token").asText();
    }

    private static long firstProductId(String status) throws Exception {
        String json = send("GET", "/api/admin/products?status=" + status + "&size=1", adminToken, null).body();
        return MAPPER.readTree(json).path("data").path("records").get(0).path("id").asLong();
    }

    private static long firstProductIdNotOwnedBy(String status, long ownerId) throws Exception {
        String json = send("GET", "/api/admin/products?status=" + status + "&size=30", adminToken, null).body();
        for (JsonNode node : MAPPER.readTree(json).path("data").path("records")) {
            if (node.path("sellerId").asLong() != ownerId) {
                return node.path("id").asLong();
            }
        }
        throw new IllegalStateException("没有找到符合条件的在售商品");
    }

    /** 找一个在售、不属于该买家、且该买家当前没有进行中交易的商品（场景 4 用） */
    private static long firstProductIdWithoutActiveTradeFor(long buyerId) throws Exception {
        String json = send("GET", "/api/admin/products?status=ON_SALE&size=50", adminToken, null).body();
        for (JsonNode node : MAPPER.readTree(json).path("data").path("records")) {
            long id = node.path("id").asLong();
            if (node.path("sellerId").asLong() == buyerId) {
                continue;
            }
            int active = queryInt("SELECT COUNT(*) FROM trade WHERE product_id = " + id
                    + " AND buyer_id = " + buyerId + " AND status NOT IN "
                    + "('COMPLETED','CANCELLED','EXPIRED','REJECTED')");
            if (active == 0) {
                return id;
            }
        }
        throw new IllegalStateException("没有找到可用的在售商品（该买家对它们都已有进行中的交易）");
    }

    private static HttpResponse<String> post(String path, String token, String body) throws Exception {
        return send("POST", path, token, body);
    }

    private static HttpResponse<String> send(String method, String path, String token, String body)
            throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(BASE + path))
                .timeout(Duration.ofSeconds(30));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.header("Content-Type", "application/json; charset=utf-8")
                    .method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        return CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static java.sql.Connection connect() throws Exception {
        return java.sql.DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/campus_second_hand?useUnicode=true&characterEncoding=utf-8&serverTimezone=Asia/Shanghai",
                "root", dbPassword);
    }

    /** 通过 JDBC 还原测试期间改动的数据 */
    private static void executeUpdate(String sql) throws Exception {
        try (java.sql.Connection conn = connect();
             java.sql.Statement st = conn.createStatement()) {
            st.executeUpdate(sql);
        }
    }

    private static int queryInt(String sql) throws Exception {
        try (java.sql.Connection conn = connect();
             java.sql.Statement st = conn.createStatement();
             java.sql.ResultSet rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static long queryLong(String sql) throws Exception {
        try (java.sql.Connection conn = connect();
             java.sql.Statement st = conn.createStatement();
             java.sql.ResultSet rs = st.executeQuery(sql)) {
            if (!rs.next()) {
                throw new IllegalStateException("查询没有返回结果：" + sql);
            }
            return rs.getLong(1);
        }
    }
}
