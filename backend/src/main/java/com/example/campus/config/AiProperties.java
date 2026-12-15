package com.example.campus.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * AI 辅助功能配置（SRS 21 / 计划书阶段 13）。
 *
 * API Key 只从环境变量或本地覆盖配置读取，绝不写进 application.yml 提交（计划书 17.11）：
 *   - 环境变量：DEEPSEEK_API_KEY
 *   - 或本地覆盖：backend/src/main/resources/application-local.yml（已在 .gitignore 中）
 *
 * 没有配置 Key 时 {@link #configured()} 为 false，所有 AI 接口返回"未启用"的友好提示，
 * 正常发布、协商、下单流程完全不受影响。
 */
@Data
@Component
@ConfigurationProperties(prefix = "platform.ai")
public class AiProperties {

    /** 总开关：置为 false 可整体关闭 AI 辅助 */
    private boolean enabled = true;

    /** DeepSeek 官方兼容 OpenAI 协议的地址 */
    private String baseUrl = "https://api.deepseek.com";

    /** 调用密钥，留空即视为未配置 */
    private String apiKey = "";

    private String model = "deepseek-chat";

    /**
     * 图片识别用的多模态模型。实测官方 API 里 deepseek-flash 能吃图片，
     * deepseek-v4-pro 对同一张图片会回"无法判断"，因此视觉任务单独配置一个模型。
     */
    private String visionModel = "deepseek-flash";

    /**
     * 视觉模型单次回复上限。多模态模型会先产出推理内容再给答案，
     * 上限太小会出现 content 为空、finish_reason=length 的截断情况。
     */
    private int visionMaxTokens = 1500;

    /** 单次调用超时（秒），超时按"AI 不可用"降级处理 */
    private int timeoutSeconds = 20;

    /** 单次回复的最大 token 数，防止异常长回复拖慢页面 */
    private int maxTokens = 800;

    public boolean configured() {
        return enabled && StringUtils.hasText(apiKey);
    }

    /** 价格参考的网页检索（方案 A）：没配 Key 就自动只用平台数据（方案 C） */
    private PriceSearch priceSearch = new PriceSearch();

    @Data
    public static class PriceSearch {

        /** 置 false 可整体关闭网页检索，只保留平台统计口径 */
        private boolean enabled = true;

        /**
         * 检索服务地址。默认按 Tavily 的接口形状实现（LLM 场景常用的搜索 API），
         * 换成别的服务时只需替换 PriceSearchClient 里的请求与解析。
         */
        private String baseUrl = "https://api.tavily.com";

        private String apiKey = "";

        /** 单次检索返回的条目数 */
        private int maxResults = 5;

        public boolean configured() {
            return enabled && StringUtils.hasText(apiKey);
        }
    }
}
