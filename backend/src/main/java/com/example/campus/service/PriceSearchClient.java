package com.example.campus.service;

import com.example.campus.config.AiProperties;
import com.example.campus.vo.WebPriceItemVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 价格参考方案 A：多平台价格检索。
 *
 * 按 Tavily 的接口形状实现（LLM 场景常用的搜索 API，返回 results[{title,url,content}]），
 * 换服务商时只需要改这里的请求体与解析。
 *
 * 没配 Key 时不报错、返回空列表，上层自动退化为只用平台数据（方案 C）——
 * 价格参考因此不依赖外部检索也能跑起来。
 */
@Slf4j
@Component
public class PriceSearchClient {

    /** 从标题/摘要里抓价格：支持 ¥199、￥199.5、199 元、RMB 199 等常见写法 */
    private static final Pattern PRICE_PATTERN =
            Pattern.compile("(?:[¥￥]\\s*|RMB\\s*|rmb\\s*)?(\\d{1,6}(?:\\.\\d{1,2})?)\\s*(?:元|块)?");

    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public PriceSearchClient(AiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        Duration timeout = Duration.ofSeconds(Math.max(1, properties.getTimeoutSeconds()));
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        this.restClient = RestClient.builder()
                .baseUrl(properties.getPriceSearch().getBaseUrl())
                .requestFactory(factory)
                .build();
    }

    /** 是否具备检索条件 */
    public boolean available() {
        return properties.configured() && properties.getPriceSearch().configured();
    }

    /**
     * 检索一次，返回带价格线索的条目。
     * 任何异常都只记日志并返回空列表：价格参考的主体是平台统计，检索只是加分项。
     */
    public List<WebPriceItemVO> search(String query) {
        if (!available() || !StringUtils.hasText(query)) {
            return List.of();
        }
        try {
            Map<String, Object> body = Map.of(
                    "api_key", properties.getPriceSearch().getApiKey(),
                    "query", query,
                    "max_results", properties.getPriceSearch().getMaxResults(),
                    "search_depth", "basic",
                    "include_answer", false,
                    "include_raw_content", false);

            String raw = restClient.post()
                    .uri("/search")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            return parse(raw);
        } catch (Exception e) {
            log.warn("价格检索失败，已跳过网页口径: {}", e.getMessage());
            return List.of();
        }
    }

    private List<WebPriceItemVO> parse(String raw) throws Exception {
        if (!StringUtils.hasText(raw)) {
            return List.of();
        }
        JsonNode root = objectMapper.readTree(raw);
        List<WebPriceItemVO> items = new ArrayList<>();
        for (JsonNode node : root.path("results")) {
            WebPriceItemVO item = new WebPriceItemVO();
            item.setTitle(node.path("title").asText("").trim());
            item.setUrl(node.path("url").asText("").trim());
            item.setSite(siteOf(item.getUrl()));
            String snippet = node.path("content").asText("").trim();
            item.setSnippet(snippet.length() > 160 ? snippet.substring(0, 160) + "..." : snippet);
            item.setPrice(extractPrice(item.getTitle() + " " + snippet));
            items.add(item);
        }
        return items;
    }

    private String siteOf(String url) {
        try {
            String host = java.net.URI.create(url).getHost();
            return host == null ? "" : host.replaceFirst("^www\\.", "");
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * 抽价格时刻意保守：只认 10 元到 999999 元之间的数，
     * 避免把年份（2026）、型号编号（iPhone 13）当成价格。
     */
    private BigDecimal extractPrice(String text) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        Matcher matcher = PRICE_PATTERN.matcher(text);
        while (matcher.find()) {
            try {
                BigDecimal value = new BigDecimal(matcher.group(1));
                if (value.compareTo(BigDecimal.TEN) >= 0 && value.compareTo(new BigDecimal("999999")) <= 0) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                // 继续找下一个
            }
        }
        return null;
    }
}
