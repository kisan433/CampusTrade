package com.example.campus.service.impl;

import com.example.campus.dto.AiDescriptionRequest;
import com.example.campus.dto.AiImageRecognizeRequest;
import com.example.campus.dto.AiScheduleRequest;
import com.example.campus.dto.PriceReferenceRequest;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campus.entity.Category;
import com.example.campus.entity.CampusTradeLocation;
import com.example.campus.entity.Product;
import com.example.campus.entity.ProductImage;
import com.example.campus.enums.ProductStatus;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.CategoryMapper;
import com.example.campus.mapper.CampusTradeLocationMapper;
import com.example.campus.mapper.ProductImageMapper;
import com.example.campus.mapper.ProductMapper;
import com.example.campus.service.PriceSearchClient;
import com.example.campus.support.PriceRangeCalculator;
import com.example.campus.service.AiAssistService;
import com.example.campus.service.AiClient;
import com.example.campus.service.TradeService;
import com.example.campus.vo.AppointmentVO;
import com.example.campus.vo.ProductDraftSuggestionVO;
import com.example.campus.vo.ProductReviewVO;
import com.example.campus.vo.PriceReferenceVO;
import com.example.campus.vo.ProposalVO;
import com.example.campus.vo.RiskTipVO;
import com.example.campus.vo.ScheduleSuggestionVO;
import com.example.campus.vo.TradeDetailVO;
import com.example.campus.vo.TradeMessageVO;
import com.example.campus.vo.TradeRiskTipsVO;
import com.example.campus.vo.WebPriceItemVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * AI 辅助实现（SRS 21 / 计划书 8.2、8.3）。
 *
 * 两个要点：
 *   1. 提示词里写死"不许编造"，因为二手场景里 AI 一旦虚构电池健康度、维修史这类信息，
 *      卖家按建议发出去就变成了虚假描述，责任最终落在平台；
 *   2. 只发送完成本次任务必需的文本（8.7 数据最小化），
 *      不带用户 ID、手机号、JWT、数据库信息。
 */
@Slf4j
@Service
public class AiAssistServiceImpl implements AiAssistService {

    private static final String DESCRIPTION_SYSTEM_PROMPT = """
            你是校园二手交易平台的商品描述助手，帮卖家把口语化的描述整理成规范的二手商品介绍。
            必须遵守：
            1. 只使用卖家已经给出的信息，绝对不要编造品牌、型号、参数、维修史或使用情况；
            2. 信息缺失时，用「待补充：xxx」的形式列出建议卖家补充的点，而不是替卖家填一个值；
            3. 不夸大成色，不写「绝对正品」「假一赔十」这类无法保证的表述；
            4. 输出 3 到 6 行中文纯文本，不要 Markdown 标题、不要序号套话、不要解释你在做什么。
            """;

    private static final String TRADE_SYSTEM_PROMPT = """
            你是校园二手交易平台的协商记录助手，为交易双方生成一段简短的事实性摘要。
            必须遵守：
            1. 只陈述已有记录里的事实：当前价格、交易日期与时间、交易地点、支付约定、双方确认情况、当前状态；
            2. 不评价谁对谁错，不判断交易是否安全或合法，不建议绕过平台付款；
            3. 中文纯文本，最多 8 行，不要 Markdown 标题。
            """;

    /** 单条留言截断长度与纳入摘要的留言条数，避免提示词无限膨胀 */
    private static final int MESSAGE_MAX_CHARS = 200;
    private static final int MESSAGE_LIMIT = 30;

    private static final String IMAGE_SYSTEM_PROMPT = """
            你是校园二手交易平台的商品信息识别助手，根据卖家上传的商品照片整理出待填写的商品信息。
            必须遵守：
            1. 只写照片里能直接看出来的内容，看不清、拍不到、需要卖家确认的一律填「待确认」，
               绝对不要编造品牌、型号、容量、维修史、电池健康度这类看不见的信息；
            2. 分类只能从给定列表里挑一个，原样输出名称；
            3. 成色只能从这几个档位里挑：全新、99新、95新、9成新、8成新、7成新及以下；
               无法判断时填「待确认」；
            4. description 必须写出照片里可见的内容（颜色、形状、结构、材质观感、可见的文字或图案），
               只有整张照片完全无法辨认时才填「待确认」；不要因为某一处不确定就把整段描述写成待确认；
            5. 只输出一个 JSON 对象，不要 Markdown 代码块、不要解释、不要多余文字。字段固定为：
               {"title":"","categoryName":"","condition":"","usageDuration":"","description":"","defectDescription":"","accessoryDescription":""}
            """;

    /** 识别用的图片统一缩到最长边 1024 再转 JPEG，控制请求体大小与调用成本 */
    private static final int IMAGE_MAX_EDGE = 1024;

    /** 模型用来表示"看不出来"的几种写法，统一按未识别处理 */
    private static final List<String> UNCERTAIN_MARKERS =
            List.of("待确认", "无法判断", "无法确定", "不确定", "未知", "看不清");

    private static final List<String> SUGGESTION_FIELDS = List.of(
            "title", "categoryName", "condition", "usageDuration",
            "description", "defectDescription", "accessoryDescription");

    /** 成色白名单，与 ProductSaveRequest 的正则保持一致，识别结果不在其中就当作未识别 */
    private static final List<String> CONDITIONS =
            List.of("全新", "99新", "95新", "9成新", "8成新", "7成新及以下");

    private final AiClient aiClient;
    private final TradeService tradeService;
    private final CategoryMapper categoryMapper;
    private final CampusTradeLocationMapper campusTradeLocationMapper;
    private final ProductMapper productMapper;
    private final ProductImageMapper productImageMapper;
    private final PriceSearchClient priceSearchClient;
    private final PriceRangeCalculator priceRangeCalculator;
    private final ObjectMapper objectMapper;
    private final Path uploadDir;

    public AiAssistServiceImpl(AiClient aiClient,
                              TradeService tradeService,
                              CategoryMapper categoryMapper,
                              CampusTradeLocationMapper campusTradeLocationMapper,
                              ProductMapper productMapper,
                              ProductImageMapper productImageMapper,
                              PriceSearchClient priceSearchClient,
                              PriceRangeCalculator priceRangeCalculator,
                              ObjectMapper objectMapper,
                              @Value("${upload.path}") String uploadPath) {
        this.aiClient = aiClient;
        this.tradeService = tradeService;
        this.categoryMapper = categoryMapper;
        this.campusTradeLocationMapper = campusTradeLocationMapper;
        this.productMapper = productMapper;
        this.productImageMapper = productImageMapper;
        this.priceSearchClient = priceSearchClient;
        this.priceRangeCalculator = priceRangeCalculator;
        this.objectMapper = objectMapper;
        // 与 FileServiceImpl 保持一致：先转绝对路径再 normalize
        this.uploadDir = Paths.get(uploadPath).toAbsolutePath().normalize();
    }

    @Override
    public String optimizeProductDescription(Long userId, AiDescriptionRequest request) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("商品名称：").append(request.getTitle()).append('\n');
        appendIfPresent(prompt, "商品分类", request.getCategoryName());
        appendIfPresent(prompt, "成色", request.getCondition());
        appendIfPresent(prompt, "使用时长", request.getUsageDuration());
        appendIfPresent(prompt, "卖家填写的描述", request.getDescription());
        appendIfPresent(prompt, "瑕疵说明", request.getDefectDescription());
        appendIfPresent(prompt, "配件情况", request.getAccessoryDescription());
        prompt.append('\n').append("请据此整理出可以直接发布的商品描述。");

        return aiClient.chat(DESCRIPTION_SYSTEM_PROMPT, prompt.toString());
    }

    @Override
    public String summarizeTrade(Long userId, Long tradeId) {
        // 复用交易详情的权限校验：非交易双方直接在这里被拒绝
        TradeDetailVO detail = tradeService.getDetail(userId, tradeId);

        StringBuilder prompt = new StringBuilder();
        prompt.append("商品：").append(detail.getProductTitle()).append('\n');
        prompt.append("交易状态：").append(detail.getStatus()).append('\n');
        prompt.append("买家确认收货：").append(Integer.valueOf(1).equals(detail.getBuyerConfirmed()) ? "是" : "否").append('\n');
        prompt.append("卖家确认交付：").append(Integer.valueOf(1).equals(detail.getSellerConfirmed()) ? "是" : "否").append('\n');
        if (detail.getFinalPrice() != null) {
            prompt.append("成交价：").append(detail.getFinalPrice()).append(" 元\n");
        }
        AppointmentVO appointment = detail.getAppointment();
        if (appointment != null) {
            prompt.append("已确认预约：").append(appointment.getTradeDate()).append(' ')
                    .append(appointment.getStartTime()).append(' ');
            String location = locationText(appointment.getCampus(), appointment.getArea(),
                    appointment.getLocationName(), appointment.getLocationText());
            prompt.append(StringUtils.hasText(location) ? location : "地点未填写").append('\n');
        }

        List<ProposalVO> proposals = detail.getProposals() == null ? List.of() : detail.getProposals();
        prompt.append("\n协商方案（按轮次，方案方用买家/卖家表示）：\n");
        if (proposals.isEmpty()) {
            prompt.append("（无）\n");
        }
        for (ProposalVO proposal : proposals) {
            prompt.append("- 第").append(proposal.getVersion()).append("轮 ")
                    .append(Boolean.TRUE.equals(proposal.getProposerIsBuyer()) ? "买家" : "卖家")
                    .append("提出：").append(proposal.getPrice()).append(" 元");
            if (proposal.getTradeDate() != null) {
                prompt.append("，时间 ").append(proposal.getTradeDate()).append(' ')
                        .append(proposal.getTradeTimeStart() == null ? "" : proposal.getTradeTimeStart());
            }
            String proposalLocation = locationText(null, null, proposal.getLocationName(), proposal.getLocationText());
            if (StringUtils.hasText(proposalLocation)) {
                prompt.append("，地点 ").append(proposalLocation);
            }
            if (StringUtils.hasText(proposal.getPayChannelLabel())) {
                prompt.append("，支付方式 ").append(proposal.getPayChannelLabel());
            }
            prompt.append("，状态 ").append(proposal.getStatus());
            if (StringUtils.hasText(proposal.getMessage())) {
                prompt.append("，附言：").append(truncate(proposal.getMessage()));
            }
            prompt.append('\n');
        }

        List<TradeMessageVO> messages = detail.getMessages() == null ? List.of() : detail.getMessages();
        prompt.append("\n留言（最多取最近 ").append(MESSAGE_LIMIT).append(" 条）：\n");
        List<String> lines = new ArrayList<>();
        for (TradeMessageVO message : messages) {
            // 系统消息直接写"系统"，用户消息按买家/卖家标注，不发送昵称
            String speaker = speakerOf(message, detail);
            if (!StringUtils.hasText(message.getContent())) {
                continue;
            }
            lines.add(speaker + "：" + truncate(message.getContent()));
        }
        int from = Math.max(0, lines.size() - MESSAGE_LIMIT);
        if (lines.isEmpty()) {
            prompt.append("（无）\n");
        } else {
            lines.subList(from, lines.size()).forEach(line -> prompt.append(line).append('\n'));
        }

        prompt.append("\n请输出当前的协商结果与状态摘要。");
        return aiClient.chat(TRADE_SYSTEM_PROMPT, prompt.toString());
    }

    private void appendIfPresent(StringBuilder prompt, String label, String value) {
        if (StringUtils.hasText(value)) {
            prompt.append(label).append('：').append(value).append('\n');
        }
    }

    // ==================== 风险提示（SRS 21.5 / 计划书 8.6） ====================

    private static final String RISK_SYSTEM_PROMPT = """
            你是校园二手交易平台的风险提示助手，只根据给定的协商记录，指出需要双方留意的信号。
            必须遵守：
            1. 只指出记录里真实出现的信号，例如催促付款、要求转到平台外联系或付款、拒绝当面交易、
               商品信息与描述矛盾、反复变更约定等；没有就返回空数组，不要臆测；
            2. 不判断交易是否违法、不下"对方是骗子"这类结论，也不承诺交易安全；
            3. 每条提示都要给出具体依据，语气中性、面向操作建议；
            4. 最多 3 条，只输出 JSON 数组，不要 Markdown 代码块、不要解释：
               [{"level":"HIGH|MEDIUM|INFO","title":"短标题","detail":"依据与建议"}]
            """;

    /** 平台外交易的常见话术关键词，命中即提示核实（命中不等于违规，措辞留有余地） */
    private static final List<String> OFF_PLATFORM_KEYWORDS = List.of(
            "微信", "加微", "qq", "加好友", "私下", "平台外", "脱离平台",
            "直接转账", "先付款", "先打款", "先给钱", "红包", "扫码付款", "发收款码");

    private static final int MAX_TIPS = 8;
    private static final List<String> RISK_LEVELS = List.of("HIGH", "MEDIUM", "INFO");

    // ==================== 管理端商品预审（SRS 24 的 AI 辅助） ====================

    private static final String REVIEW_SYSTEM_PROMPT = """
            你是校园二手交易平台的商品审核助手，帮管理员快速定位需要核实的点。
            必须遵守：
            1. 只看给定信息，指出：标题党或夸大宣传、疑似违禁或违规品类、文案里含联系方式或引流意图、
               描述与分类/成色明显矛盾、关键信息缺失（无图、无描述、无成色依据）、价格明显异常；
            2. 不要给出「通过」或「退回」的结论，那是管理员的职责；你只列出需要人工核实的点；
            3. 没有发现明显问题时，points 返回空数组，riskLevel 用 LOW；
            4. 最多 4 条，只输出 JSON，不要 Markdown 代码块、不要解释：
               {"riskLevel":"HIGH|MEDIUM|LOW","summary":"一句话结论","points":[{"level":"HIGH|MEDIUM|INFO","title":"短标题","detail":"依据与建议核对的内容"}]}
            """;

    // ==================== 图片识别（多模态，SRS 21.1 的进阶形态） ====================

    @Override
    public ProductDraftSuggestionVO suggestFromImages(Long userId, AiImageRecognizeRequest request) {
        List<AiClient.InlineImage> images = request.getImageUrls().stream()
                .map(this::loadInlineImage)
                .toList();

        List<Category> categories = categoryMapper.selectList(
                new LambdaQueryWrapper<Category>().eq(Category::getStatus, 1));
        String categoryNames = categories.stream()
                .map(Category::getName)
                .collect(Collectors.joining("、"));

        String userPrompt = "请识别这 " + images.size() + " 张商品照片，按约定字段输出 JSON。\n"
                + (StringUtils.hasText(categoryNames)
                ? "可选分类（只能选其中之一）：" + categoryNames
                : "可选分类：（当前没有启用中的分类）");

        String raw = aiClient.chatWithImages(IMAGE_SYSTEM_PROMPT, userPrompt, images);
        return toSuggestion(raw, categories);
    }

    /**
     * 读取本站上传的商品图并转成模型可直接吃的内联图片。
     * 只接受 /uploads/ 前缀，路径 resolve 后必须仍在上传目录内，避免路径穿越读取任意文件。
     */
    private AiClient.InlineImage loadInlineImage(String url) {
        if (!StringUtils.hasText(url) || !url.startsWith("/uploads/")) {
            throw new BusinessException("图片地址不合法，请重新上传");
        }
        Path file = uploadDir.resolve(url.substring("/uploads/".length())).normalize();
        if (!file.startsWith(uploadDir) || !Files.isRegularFile(file)) {
            throw new BusinessException("图片不存在或已失效，请重新上传");
        }

        try {
            BufferedImage source = ImageIO.read(file.toFile());
            if (source == null) {
                // JDK 自带解码器不支持 webp 等格式，明确提示而不是发给模型碰运气
                throw new BusinessException("该图片格式暂不支持 AI 识别，请改用 jpg 或 png 重新上传");
            }
            byte[] jpeg = toJpeg(source);
            return new AiClient.InlineImage("image/jpeg", Base64.getEncoder().encodeToString(jpeg));
        } catch (IOException e) {
            throw new BusinessException("读取图片失败，请重新上传");
        }
    }

    /** 等比缩放到最长边 IMAGE_MAX_EDGE 以内，再以 JPEG 输出，控制请求体大小与调用成本 */
    private byte[] toJpeg(BufferedImage source) throws IOException {
        BufferedImage rgb = source.getType() == BufferedImage.TYPE_INT_RGB ? source : toRgb(source);
        int longest = Math.max(rgb.getWidth(), rgb.getHeight());
        BufferedImage target = rgb;
        if (longest > IMAGE_MAX_EDGE) {
            int width = Math.max(1, rgb.getWidth() * IMAGE_MAX_EDGE / longest);
            int height = Math.max(1, rgb.getHeight() * IMAGE_MAX_EDGE / longest);
            target = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = target.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(rgb, 0, 0, width, height, null);
            graphics.dispose();
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(0.85f);
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            writer.write(null, new IIOImage(target, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    /** JPEG 不支持透明通道，带 alpha 的 PNG 先铺白底再转 RGB */
    private BufferedImage toRgb(BufferedImage source) {
        BufferedImage rgb = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = rgb.createGraphics();
        graphics.setColor(java.awt.Color.WHITE);
        graphics.fillRect(0, 0, source.getWidth(), source.getHeight());
        graphics.drawImage(source, 0, 0, null);
        graphics.dispose();
        return rgb;
    }

    /**
     * 把模型返回的 JSON 转成草稿对象。
     * 解析失败时兜底成"只填描述"——宁可少填，也不能因为格式问题让整个识别白跑或写入垃圾数据。
     */
    private ProductDraftSuggestionVO toSuggestion(String raw, List<Category> categories) {
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        JsonNode node = null;
        if (start >= 0 && end > start) {
            try {
                node = objectMapper.readTree(raw.substring(start, end + 1));
            } catch (Exception e) {
                log.warn("AI 图片识别返回的内容不是合法 JSON，按纯文本兜底");
            }
        }

        ProductDraftSuggestionVO vo = new ProductDraftSuggestionVO();
        List<String> uncertain = new ArrayList<>();
        if (node == null) {
            vo.setDescription(raw.trim());
            uncertain.addAll(SUGGESTION_FIELDS);
            uncertain.remove("description");
            vo.setUncertainFields(uncertain);
            return vo;
        }

        Map<String, String> values = new LinkedHashMap<>();
        for (String field : SUGGESTION_FIELDS) {
            String value = textOf(node, field);
            if (!StringUtils.hasText(value) || isUncertain(value)
                    || ("condition".equals(field) && !CONDITIONS.contains(value))) {
                uncertain.add(field);
                value = null;
            }
            values.put(field, value);
        }

        vo.setTitle(values.get("title"));
        vo.setCategoryName(values.get("categoryName"));
        vo.setCondition(values.get("condition"));
        vo.setUsageDuration(values.get("usageDuration"));
        vo.setDescription(values.get("description"));
        vo.setDefectDescription(values.get("defectDescription"));
        vo.setAccessoryDescription(values.get("accessoryDescription"));

        // 分类名必须落在启用中的分类里才回填 ID，否则留给卖家自己选
        if (StringUtils.hasText(vo.getCategoryName())) {
            categories.stream()
                    .filter(category -> category.getName().equals(vo.getCategoryName()))
                    .findFirst()
                    .ifPresent(category -> vo.setCategoryId(category.getId()));
            if (vo.getCategoryId() == null) {
                uncertain.add("categoryName");
            }
        }
        vo.setUncertainFields(uncertain);
        return vo;
    }

    private String textOf(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isTextual() ? value.asText().trim() : "";
    }

    private boolean isUncertain(String value) {
        // 只在"整段内容就是这句套话"时才算未识别：
        // 否则像"封面为深蓝色，看不清是否有品牌标识"这种有信息量的描述会被误删。
        String trimmed = value.trim();
        for (String marker : UNCERTAIN_MARKERS) {
            if (trimmed.equals(marker) || trimmed.startsWith(marker)) {
                return trimmed.length() <= marker.length() + 12;
            }
        }
        return false;
    }

    private String locationText(String campus, String area, String name, String text) {
        StringBuilder location = new StringBuilder();
        appendPart(location, campus);
        appendPart(location, area);
        appendPart(location, name);
        if (StringUtils.hasText(text)) {
            location.append(location.length() > 0 ? "（" + text + "）" : text);
        }
        return location.toString();
    }

    private void appendPart(StringBuilder target, String part) {
        if (StringUtils.hasText(part)) {
            if (target.length() > 0) {
                target.append(" · ");
            }
            target.append(part);
        }
    }

    /** 判断留言由谁发出：只区分买家 / 卖家 / 系统，不把昵称发给外部服务 */
    private String speakerOf(TradeMessageVO message, TradeDetailVO detail) {
        Long senderId = message.getSenderId();
        if (senderId == null) {
            return "系统";
        }
        if (senderId.equals(detail.getBuyerId())) {
            return "买家";
        }
        if (detail.getSeller() != null && senderId.equals(detail.getSeller().getSellerId())) {
            return "卖家";
        }
        return "系统";
    }

    // ==================== 风险提示实现 ====================

    @Override
    public TradeRiskTipsVO riskTips(Long userId, Long tradeId) {
        // 复用交易详情的权限校验：非交易双方在这里被拒绝
        TradeDetailVO detail = tradeService.getDetail(userId, tradeId);
        List<RiskTipVO> tips = new ArrayList<>(ruleTips(detail));

        boolean aiUsed = false;
        if (aiClient.available()) {
            try {
                tips.addAll(aiRiskTips(detail));
                aiUsed = true;
            } catch (BusinessException e) {
                // 风险提示不依赖 AI：模型不可用时规则部分照常返回
                log.warn("AI 风险分析不可用，仅返回规则提示: {}", e.getMessage());
            }
        }

        tips.sort(Comparator.comparingInt(tip -> levelWeight(tip.getLevel())));
        List<RiskTipVO> limited = tips.size() > MAX_TIPS ? tips.subList(0, MAX_TIPS) : tips;
        return new TradeRiskTipsVO(aiUsed, new ArrayList<>(limited));
    }

    /**
     * 规则判定部分：只依赖结构化数据，可复现、可解释，也不花调用成本。
     * 这些恰好覆盖 SRS 21.5 里能客观判断的几条（地点、改约次数、信息缺失）。
     */
    private List<RiskTipVO> ruleTips(TradeDetailVO detail) {
        List<RiskTipVO> tips = new ArrayList<>();

        // 1. 平台外交易话术：命中关键词只提示"核实"，不直接定性
        List<String> texts = new ArrayList<>();
        for (ProposalVO proposal : nullSafe(detail.getProposals())) {
            if (StringUtils.hasText(proposal.getMessage())) {
                texts.add(proposal.getMessage());
            }
        }
        for (TradeMessageVO message : nullSafe(detail.getMessages())) {
            if (StringUtils.hasText(message.getContent())) {
                texts.add(message.getContent());
            }
        }
        List<String> hits = OFF_PLATFORM_KEYWORDS.stream()
                .filter(keyword -> texts.stream().anyMatch(text -> text.toLowerCase().contains(keyword)))
                .distinct()
                .toList();
        if (!hits.isEmpty()) {
            tips.add(RiskTipVO.rule("HIGH", "出现平台外交易相关的表述",
                    "协商记录里出现了「" + String.join("、", hits) + "」这类字眼。"
                            + "平台只记录交易过程，不代收、不垫付、不追偿，建议坚持在平台内沟通、当面验货后再付款。"));
        }

        // 2. 多次改约：统计方案里出现过的不同日期
        Set<String> meetingDates = new TreeSet<>();
        for (ProposalVO proposal : nullSafe(detail.getProposals())) {
            if (proposal.getTradeDate() != null) {
                meetingDates.add(proposal.getTradeDate().toString());
            }
        }
        if (meetingDates.size() >= 3) {
            tips.add(RiskTipVO.rule("MEDIUM", "交易时间被多次变更",
                    "协商过程中出现过 " + meetingDates.size() + " 个不同的约定日期，"
                            + "建议在临近交易前再确认一次时间，避免白跑。"));
        }

        // 3. 交易地点：是否落在平台登记的校园交易点
        AppointmentVO appointment = detail.getAppointment();
        if (appointment == null) {
            boolean hasAnyLocation = nullSafe(detail.getProposals()).stream()
                    .anyMatch(proposal -> StringUtils.hasText(proposal.getLocationName())
                            || StringUtils.hasText(proposal.getLocationText()));
            tips.add(RiskTipVO.rule("MEDIUM", hasAnyLocation ? "尚未确定交易地点" : "交易地点信息缺失",
                    "建议选择图书馆、食堂、宿舍楼下等校园公共区域当面交易，便于双方及时核对商品。"));
        } else if (!StringUtils.hasText(appointment.getLocationName())) {
            tips.add(RiskTipVO.rule("MEDIUM", "约定的地点不是平台登记的校园交易点",
                    "当前约定为「" + (StringUtils.hasText(appointment.getLocationText())
                            ? appointment.getLocationText() : "自定义地点")
                            + "」。建议改到校园内的公共区域，避免偏僻或人流稀少的位置。"));
        } else {
            tips.add(RiskTipVO.rule("INFO", "已约定校园公共交易点",
                    "地点为「" + describeAppointment(appointment) + "」，仍建议在白天、人流较多的时段当面验货。"));
        }

        // 4. 商品信息是否完整：缺描述或缺图片都会给买家判断造成困难
        Product product = detail.getProductId() == null ? null : productMapper.selectById(detail.getProductId());
        if (product != null) {
            boolean noDescription = !StringUtils.hasText(product.getDescription());
            boolean noImages = productImageMapper.selectCount(
                    new LambdaQueryWrapper<ProductImage>().eq(ProductImage::getProductId, product.getId())) == 0;
            if (noDescription || noImages) {
                List<String> missing = new ArrayList<>();
                if (noDescription) {
                    missing.add("商品描述");
                }
                if (noImages) {
                    missing.add("商品图片");
                }
                tips.add(RiskTipVO.rule("MEDIUM", "商品信息不完整",
                        "该商品缺少" + String.join("和", missing) + "，难以判断实物情况，"
                                + "建议交易前要求卖家补充，或现场仔细验货。"));
            }
        }

        // 5. 买家视角：卖家还没有历史评价时提示先验货
        if ("BUYER".equals(detail.getRole()) && detail.getSeller() != null
                && detail.getSeller().getRatingCount() != null && detail.getSeller().getRatingCount() == 0) {
            tips.add(RiskTipVO.rule("INFO", "卖家暂无历史评价",
                    "该卖家还没有完成交易评价记录，建议当面验货、确认无误后再付款。"));
        }

        return tips;
    }

    /** AI 部分：只补充话术类信号，输出受限的 JSON 数组 */
    private List<RiskTipVO> aiRiskTips(TradeDetailVO detail) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("交易状态：").append(detail.getStatus()).append('\n');
        prompt.append("商品：").append(detail.getProductTitle()).append('\n');
        AppointmentVO appointment = detail.getAppointment();
        if (appointment != null) {
            prompt.append("已确认预约：").append(appointment.getTradeDate()).append(' ')
                    .append(appointment.getStartTime()).append(' ')
                    .append(describeAppointment(appointment)).append('\n');
        }

        prompt.append("\n协商方案：\n");
        for (ProposalVO proposal : nullSafe(detail.getProposals())) {
            prompt.append("- 第").append(proposal.getVersion()).append("轮 ")
                    .append(Boolean.TRUE.equals(proposal.getProposerIsBuyer()) ? "买家" : "卖家")
                    .append("：").append(proposal.getPrice()).append(" 元");
            if (proposal.getTradeDate() != null) {
                prompt.append("，时间 ").append(proposal.getTradeDate());
            }
            if (StringUtils.hasText(proposal.getMessage())) {
                prompt.append("，附言：").append(truncate(proposal.getMessage()));
            }
            prompt.append('\n');
        }

        prompt.append("\n留言：\n");
        List<String> lines = new ArrayList<>();
        for (TradeMessageVO message : nullSafe(detail.getMessages())) {
            if (StringUtils.hasText(message.getContent())) {
                lines.add(speakerOf(message, detail) + "：" + truncate(message.getContent()));
            }
        }
        int from = Math.max(0, lines.size() - MESSAGE_LIMIT);
        lines.subList(from, lines.size()).forEach(line -> prompt.append(line).append('\n'));

        prompt.append("\n请指出上述记录中需要双方留意的话术类信号。");
        String raw = aiClient.chat(RISK_SYSTEM_PROMPT, prompt.toString());
        return parseRiskTips(raw);
    }

    /** 解析模型返回的 JSON 数组；解析不出来就整条丢弃，不打断规则提示 */
    private List<RiskTipVO> parseRiskTips(String raw) {
        int start = raw.indexOf('[');
        int end = raw.lastIndexOf(']');
        if (start < 0 || end <= start) {
            log.warn("AI 风险提示返回的不是 JSON 数组，已忽略");
            return List.of();
        }
        try {
            JsonNode array = objectMapper.readTree(raw.substring(start, end + 1));
            List<RiskTipVO> tips = new ArrayList<>();
            for (JsonNode node : array) {
                String level = node.path("level").asText("INFO").toUpperCase();
                String title = node.path("title").asText("").trim();
                String detail = node.path("detail").asText("").trim();
                if (!StringUtils.hasText(title) || !StringUtils.hasText(detail)) {
                    continue;
                }
                tips.add(RiskTipVO.ai(RISK_LEVELS.contains(level) ? level : "INFO", title, detail));
            }
            return tips;
        } catch (Exception e) {
            log.warn("AI 风险提示解析失败，已忽略该部分");
            return List.of();
        }
    }

    private String describeAppointment(AppointmentVO appointment) {
        StringBuilder text = new StringBuilder();
        appendPart(text, appointment.getCampus());
        appendPart(text, appointment.getArea());
        appendPart(text, appointment.getLocationName());
        return text.length() > 0 ? text.toString()
                : (StringUtils.hasText(appointment.getLocationText()) ? appointment.getLocationText() : "未填写");
    }

    private int levelWeight(String level) {
        int index = RISK_LEVELS.indexOf(level);
        return index < 0 ? RISK_LEVELS.size() : index;
    }

    // ==================== 管理端预审实现 ====================

    @Override
    public ProductReviewVO reviewProduct(Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException("商品不存在");
        }
        Category category = product.getCategoryId() == null ? null
                : categoryMapper.selectById(product.getCategoryId());
        long imageCount = productImageMapper.selectCount(
                new LambdaQueryWrapper<ProductImage>().eq(ProductImage::getProductId, productId));

        StringBuilder prompt = new StringBuilder();
        prompt.append("商品名称：").append(product.getTitle()).append('\n');
        prompt.append("分类：").append(category == null ? "未分类" : category.getName()).append('\n');
        prompt.append("成色：").append(product.getCondition()).append('\n');
        prompt.append("标价：").append(product.getPrice()).append(" 元\n");
        prompt.append("图片数量：").append(imageCount).append(" 张\n");
        appendIfPresent(prompt, "使用时长", product.getUsageDuration());
        appendIfPresent(prompt, "商品描述", product.getDescription());
        appendIfPresent(prompt, "瑕疵说明", product.getDefectDescription());
        appendIfPresent(prompt, "配件情况", product.getAccessoryDescription());
        prompt.append("\n请给出这个商品需要人工核实的点。");

        String raw = aiClient.chat(REVIEW_SYSTEM_PROMPT, prompt.toString());
        return parseReview(raw);
    }

    /** 解析预审结果；结构解析不出来时抛 503，由管理员改用手工判断 */
    private ProductReviewVO parseReview(String raw) {
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start < 0 || end <= start) {
            log.warn("AI 预审返回的不是 JSON，已忽略");
            throw new BusinessException(503, "AI 预审没有返回有效结果，请人工审核");
        }
        try {
            JsonNode node = objectMapper.readTree(raw.substring(start, end + 1));
            ProductReviewVO vo = new ProductReviewVO();
            String level = node.path("riskLevel").asText("LOW").toUpperCase();
            vo.setRiskLevel(List.of("HIGH", "MEDIUM", "LOW").contains(level) ? level : "LOW");
            vo.setSummary(node.path("summary").asText("").trim());

            List<RiskTipVO> points = new ArrayList<>();
            for (JsonNode point : node.path("points")) {
                String title = point.path("title").asText("").trim();
                String detail = point.path("detail").asText("").trim();
                if (!StringUtils.hasText(title) && !StringUtils.hasText(detail)) {
                    continue;
                }
                String pointLevel = point.path("level").asText("INFO").toUpperCase();
                points.add(RiskTipVO.ai(
                        RISK_LEVELS.contains(pointLevel) ? pointLevel : "INFO",
                        StringUtils.hasText(title) ? title : "需要核实",
                        detail));
            }
            vo.setPoints(points);
            return vo;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("AI 预审结果解析失败，已忽略");
            throw new BusinessException(503, "AI 预审没有返回有效结果，请人工审核");
        }
    }

    // ==================== 时间 / 地点推荐（SRS 21.3） ====================

    private static final String SCHEDULE_SYSTEM_PROMPT = """
            你是校园二手交易平台的时间与地点推荐助手。根据双方的可用信息与平台可选交易点，给出候选面交方案。
            必须遵守：
            1. 只能从给定的校园交易点列表里选择，locationId 必须是列表里的数字 ID；
            2. 日期必须晚于今天，且用 yyyy-MM-dd 格式；时间用 24 小时制 HH:mm；
            3. 不编造用户没有表达过的可用时间；对方只说过的偏好可以参考，但要在 reason 里说明依据；
            4. 给出 2 到 3 个方案，优先人流较多、白天或傍晚的时段；
            5. 只输出 JSON，不要 Markdown 代码块、不要解释：
               {"options":[{"tradeDate":"2026-09-20","tradeTimeStart":"18:30","locationId":3,"reason":"依据"}]}
            """;

    private static final int MAX_SCHEDULE_OPTIONS = 3;

    @Override
    public List<ScheduleSuggestionVO> suggestSchedule(Long userId, Long tradeId, AiScheduleRequest request) {
        // 复用交易详情的权限校验：非交易双方在这里被拒绝
        TradeDetailVO detail = tradeService.getDetail(userId, tradeId);

        List<CampusTradeLocation> locations = campusTradeLocationMapper.selectList(
                new LambdaQueryWrapper<CampusTradeLocation>()
                        .eq(CampusTradeLocation::getStatus, 1)
                        .orderByAsc(CampusTradeLocation::getSort)
                        .orderByAsc(CampusTradeLocation::getId));
        if (locations.isEmpty()) {
            throw new BusinessException("当前没有可用的校园交易点，请先联系管理员配置");
        }

        StringBuilder prompt = new StringBuilder();
        prompt.append("今天是 ").append(LocalDate.now()).append('\n');
        prompt.append("商品：").append(detail.getProductTitle()).append('\n');
        prompt.append("我的身份：").append("BUYER".equals(detail.getRole()) ? "买家" : "卖家").append('\n');
        prompt.append("我的可用时间：").append(request.getAvailableTimes()).append('\n');
        if (StringUtils.hasText(request.getPreferredLocation())) {
            prompt.append("我的地点偏好：").append(request.getPreferredLocation()).append('\n');
        }

        prompt.append("\n对方在历史方案里提过的时间与地点：\n");
        boolean myIsBuyer = "BUYER".equals(detail.getRole());
        boolean hasHistory = false;
        for (ProposalVO proposal : nullSafe(detail.getProposals())) {
            // 只看对方提过的方案，自己提的没有参考价值
            if (Boolean.TRUE.equals(proposal.getProposerIsBuyer()) == myIsBuyer) {
                continue;
            }
            hasHistory = true;
            prompt.append("- ").append(proposal.getTradeDate());
            if (proposal.getTradeTimeStart() != null) {
                prompt.append(' ').append(proposal.getTradeTimeStart());
            }
            String location = locationText(null, null, proposal.getLocationName(), proposal.getLocationText());
            if (StringUtils.hasText(location)) {
                prompt.append("，地点 ").append(location);
            }
            prompt.append('\n');
        }
        if (!hasHistory) {
            prompt.append("（对方还没有提出过时间地点）\n");
        }

        prompt.append("\n可选校园交易点（locationId=名称）：\n");
        for (CampusTradeLocation location : locations) {
            prompt.append("- ").append(location.getId()).append('=')
                    .append(describeLocation(location)).append('\n');
        }
        prompt.append("\n请给出候选面交方案。");

        String raw = aiClient.chat(SCHEDULE_SYSTEM_PROMPT, prompt.toString());
        return parseSchedule(raw, locations);
    }

    /** 解析并校验模型给出的候选方案：日期不在过去、时间格式正确、地点必须在白名单内 */
    private List<ScheduleSuggestionVO> parseSchedule(String raw, List<CampusTradeLocation> locations) {
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start < 0 || end <= start) {
            log.warn("AI 时间地点推荐返回的不是 JSON，已忽略");
            return List.of();
        }

        Map<Long, CampusTradeLocation> byId = locations.stream()
                .collect(Collectors.toMap(CampusTradeLocation::getId, location -> location));
        List<ScheduleSuggestionVO> options = new ArrayList<>();
        try {
            JsonNode node = objectMapper.readTree(raw.substring(start, end + 1));
            for (JsonNode option : node.path("options")) {
                Long locationId = option.path("locationId").isNumber()
                        ? option.path("locationId").asLong() : null;
                CampusTradeLocation location = locationId == null ? null : byId.get(locationId);
                if (location == null) {
                    continue;
                }
                String date = option.path("tradeDate").asText("").trim();
                String time = option.path("tradeTimeStart").asText("").trim();
                if (!isFutureDate(date) || !isTime(time)) {
                    continue;
                }
                ScheduleSuggestionVO vo = new ScheduleSuggestionVO();
                vo.setTradeDate(date);
                vo.setTradeTimeStart(time);
                vo.setLocationId(location.getId());
                vo.setLocationName(describeLocation(location));
                vo.setReason(option.path("reason").asText("").trim());
                options.add(vo);
                if (options.size() >= MAX_SCHEDULE_OPTIONS) {
                    break;
                }
            }
        } catch (Exception e) {
            log.warn("AI 时间地点推荐解析失败，已忽略");
            return List.of();
        }
        return options;
    }

    private boolean isFutureDate(String date) {
        try {
            return LocalDate.parse(date).isAfter(LocalDate.now());
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isTime(String time) {
        try {
            LocalTime.parse(time);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String describeLocation(CampusTradeLocation location) {
        StringBuilder text = new StringBuilder();
        appendPart(text, location.getCampus());
        appendPart(text, location.getName());
        if (StringUtils.hasText(location.getArea())) {
            text.append("（").append(location.getArea()).append("）");
        }
        return text.toString();
    }

    // ==================== 价格参考（方案 A 网页检索 + 方案 C 平台统计） ====================

    private static final String PRICE_SYSTEM_PROMPT = """
            你是校园二手交易平台的价格参考助手。给你两组数据：本平台同类商品的统计口径，
            以及（可能有的）多平台网页检索到的价格线索。
            必须遵守：
            1. 只使用给定数据，不要编造任何数字、平台名或型号参数；
            2. 只用 2 到 3 句话说明这个区间的依据、样本量，以及影响二手价格的常见因素；
            3. 明确说明这只是参考，不能代替买家和卖家自己的判断；
            4. 如果平台样本很少，要如实说明样本少、结论仅供参考；
            5. 输出纯文本，不要 Markdown 标题、不要分点符号。
            """;

    @Override
    public PriceReferenceVO priceReference(Long userId, PriceReferenceRequest request) {
        // 详情页按 ID 取数；发布页没有商品记录，用表单字段
        Product product = request.getProductId() == null ? null : productMapper.selectById(request.getProductId());
        if (request.getProductId() != null && product == null) {
            throw new BusinessException("商品不存在");
        }
        String title = product != null ? product.getTitle() : request.getTitle();
        Long categoryId = product != null ? product.getCategoryId() : request.getCategoryId();
        String condition = product != null ? product.getCondition() : request.getCondition();
        if (!StringUtils.hasText(title)) {
            throw new BusinessException("请先填写商品名称再做价格参考");
        }

        PriceReferenceVO vo = new PriceReferenceVO();
        vo.setDisclaimer("AI 价格仅供参考，不代表真实市场价格，也不作为平台定价的建议售价或成交依据。");

        // ---- 方案 C：平台同类商品统计 ----
        PlatformSamples samples = platformSamples(categoryId, condition, product == null ? null : product.getId());
        fillPlatformRange(vo, samples, categoryId, condition);

        // ---- 方案 A：多平台网页检索（未配置搜索 Key 时自动跳过） ----
        List<WebPriceItemVO> webItems = priceSearchClient.available()
                ? priceSearchClient.search(buildPriceQuery(title, condition))
                : List.of();
        vo.setWebItems(webItems);
        vo.setWebSearchUsed(priceSearchClient.available() && !webItems.isEmpty());
        if (!priceSearchClient.available()) {
            vo.setWebSearchHint("未配置价格检索服务，当前只展示本平台统计口径");
        } else if (webItems.isEmpty()) {
            vo.setWebSearchHint("本次没有检索到可用的价格线索");
        }

        // ---- AI 只做解释：数值来自统计与检索，模型不产出数字 ----
        vo.setSummary(buildPriceSummary(vo, title, condition));
        return vo;
    }

    /**
     * 平台样本。
     *
     * @param prices           命中条件的商品价格
     * @param conditionRelaxed 是否因该成色样本不足而放宽到同类目全部商品。
     *                         这个标记必须传下去：放宽后如果口径文案还写"· 9成新"，
     *                         展示出来的依据就和真实样本对不上了。
     */
    private record PlatformSamples(List<BigDecimal> prices, int conditionMatchedCount, boolean conditionRelaxed) {
    }

    /** 取同类目（优先同成色）的在售/已售/已预订商品价格作为样本，已下架与被拒的排除 */
    private PlatformSamples platformSamples(Long categoryId, String condition, Long excludeProductId) {
        List<BigDecimal> matched = querySamples(categoryId, condition, excludeProductId);
        // 同成色样本太少时退回到同类目的全部样本，避免"成色筛完就没数据"
        if (matched.size() < PriceRangeCalculator.MIN_SAMPLE_FOR_QUARTILE && StringUtils.hasText(condition)) {
            return new PlatformSamples(querySamples(categoryId, null, excludeProductId), matched.size(), true);
        }
        return new PlatformSamples(matched, matched.size(), false);
    }

    private List<BigDecimal> querySamples(Long categoryId, String condition, Long excludeProductId) {
        if (categoryId == null) {
            return List.of();
        }
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<Product>()
                .eq(Product::getCategoryId, categoryId)
                .in(Product::getStatus, ProductStatus.ON_SALE.name(), ProductStatus.SOLD.name(),
                        ProductStatus.RESERVED.name())
                .isNotNull(Product::getPrice);
        if (excludeProductId != null) {
            wrapper.ne(Product::getId, excludeProductId);
        }
        if (StringUtils.hasText(condition)) {
            wrapper.eq(Product::getCondition, condition);
        }

        return productMapper.selectList(wrapper).stream()
                .map(Product::getPrice)
                .filter(price -> price != null && price.signum() > 0)
                .sorted()
                .collect(Collectors.toCollection(ArrayList::new));
    }

    /** 区间计算交给 PriceRangeCalculator，这里只负责把结果写进 VO 并把口径讲清楚 */
    private void fillPlatformRange(PriceReferenceVO vo, PlatformSamples samples,
                                   Long categoryId, String condition) {
        Category category = categoryId == null ? null : categoryMapper.selectById(categoryId);
        StringBuilder basis = new StringBuilder(category == null ? "该分类" : category.getName());
        if (StringUtils.hasText(condition)) {
            // 放宽过就不能再声称"按该成色统计"，否则口径文案与真实样本不符
            basis.append(samples.conditionRelaxed()
                    ? "（" + condition + "样本仅 " + samples.conditionMatchedCount()
                            + " 件，不足统计下限，已放宽到同类目全部商品）"
                    : " · " + condition);
        }

        PriceRangeCalculator.Range range = priceRangeCalculator.compute(samples.prices());
        vo.setPlatformMatchedCount((long) samples.prices().size());
        vo.setPlatformRemovedOutliers(range.removedCount());
        vo.setPlatformConditionRelaxed(samples.conditionRelaxed());
        vo.setPlatformSampleSize((long) range.sampleSize());
        if (range.empty()) {
            vo.setPlatformBasis(basis.append("：平台暂无同类样本，无法给出区间").toString());
            return;
        }

        vo.setPlatformMin(range.min());
        vo.setPlatformMax(range.max());
        vo.setPlatformMedian(range.median());

        if (!range.quartileBased()) {
            vo.setPlatformBasis(basis.append("：仅 ").append(range.sampleSize()).append(" 个样本，")
                    .append("区间为现有样本的最低到最高价，参考价值有限").toString());
            return;
        }
        basis.append("：参与统计 ").append(range.sampleSize()).append(" 件");
        if (range.removedCount() > 0) {
            basis.append("（已剔除 ").append(range.removedCount()).append(" 个离群价）");
        }
        vo.setPlatformBasis(basis.append("，区间取四分位范围").toString());
    }

    private String buildPriceQuery(String title, String condition) {
        StringBuilder query = new StringBuilder(title.trim());
        if (StringUtils.hasText(condition)) {
            query.append(' ').append(condition);
        }
        return query.append(" 二手价格 多少钱").toString();
    }

    /** 让模型把统计与检索结果写成一段人话；失败不影响数值展示 */
    private String buildPriceSummary(PriceReferenceVO vo, String title, String condition) {
        if (!aiClient.available()) {
            return null;
        }
        StringBuilder prompt = new StringBuilder();
        prompt.append("商品：").append(title).append('\n');
        if (StringUtils.hasText(condition)) {
            prompt.append("成色：").append(condition).append('\n');
        }
        prompt.append("\n平台统计口径：\n");
        prompt.append("- 样本数：").append(vo.getPlatformSampleSize()).append('\n');
        if (vo.getPlatformMin() != null) {
            prompt.append("- 参考区间：").append(vo.getPlatformMin()).append(" ~ ")
                    .append(vo.getPlatformMax()).append(" 元\n");
        }
        if (vo.getPlatformMedian() != null) {
            prompt.append("- 中位价：").append(vo.getPlatformMedian()).append(" 元\n");
        }
        if (StringUtils.hasText(vo.getPlatformBasis())) {
            prompt.append("- 口径说明：").append(vo.getPlatformBasis()).append('\n');
        }
        prompt.append("\n多平台检索线索：\n");
        if (vo.getWebItems() == null || vo.getWebItems().isEmpty()) {
            prompt.append("（本次没有检索到）\n");
        } else {
            for (WebPriceItemVO item : vo.getWebItems()) {
                prompt.append("- ").append(item.getTitle());
                if (item.getPrice() != null) {
                    prompt.append("（").append(item.getPrice()).append(" 元）");
                }
                if (StringUtils.hasText(item.getSite())) {
                    prompt.append(" 来源：").append(item.getSite());
                }
                prompt.append('\n');
            }
        }
        prompt.append("\n请写一段不超过 100 字的说明。");

        try {
            return aiClient.chat(PRICE_SYSTEM_PROMPT, prompt.toString());
        } catch (BusinessException e) {
            log.warn("价格说明生成失败，仅返回统计数值: {}", e.getMessage());
            return null;
        }
    }

    private <T> List<T> nullSafe(List<T> list) {
        return list == null ? List.of() : list;
    }

    private String truncate(String text) {
        String trimmed = text.trim().replaceAll("\\s+", " ");
        return trimmed.length() <= MESSAGE_MAX_CHARS
                ? trimmed : trimmed.substring(0, MESSAGE_MAX_CHARS) + "...";
    }
}
