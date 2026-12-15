package com.example.campus.service;

import com.example.campus.config.AiProperties;
import com.example.campus.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * 调用 DeepSeek 的对话补全接口（OpenAI 兼容协议）。
 *
 * 这是唯一与外部 AI 服务交互的地方，集中处理三件事：
 *   1. 超时：连接与读取都设上限，避免 AI 卡住把后端线程拖死；
 *   2. 降级：未配置 Key、网络异常、上游报错一律转成友好的业务提示（HTTP 503），
 *      调用方据此提示用户"手动填写即可"，正常业务流程不依赖 AI；
 *   3. 不泄密：日志里出现的 API Key 会被打码，请求体也只带提示词。
 */
@Slf4j
@Component
public class AiClient {

    /** DeepSeek 响应结构里我们用得到的部分，其余字段忽略 */
    private record ChatResponse(List<Choice> choices) {
        private record Choice(ChatMessage message) {
        }

        private record ChatMessage(String content) {
        }
    }

    private final AiProperties properties;
    private final RestClient restClient;

    public AiClient(AiProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        Duration timeout = Duration.ofSeconds(Math.max(1, properties.getTimeoutSeconds()));
        requestFactory.setConnectTimeout(timeout);
        requestFactory.setReadTimeout(timeout);
        this.restClient = RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    /** 是否具备调用条件（开关打开且配置了 Key） */
    public boolean available() {
        return properties.configured();
    }

    /** 待识别的图片：MIME 类型 + Base64 内容（不含 data URI 前缀） */
    public record InlineImage(String mimeType, String base64) {
    }

    /**
     * 带图片的对话补全，用于商品图片识别。
     * 图片以 data URI 内联进请求体——本地文件不在公网，模型无法自己去抓。
     */
    public String chatWithImages(String systemPrompt, String userPrompt, List<InlineImage> images) {
        if (!available()) {
            throw new BusinessException(503, "AI 辅助功能未启用，请手动填写");
        }
        if (images == null || images.isEmpty()) {
            throw new BusinessException("请先上传商品图片");
        }

        List<Map<String, Object>> content = new java.util.ArrayList<>();
        content.add(Map.of("type", "text", "text", userPrompt));
        for (InlineImage image : images) {
            content.add(Map.of(
                    "type", "image_url",
                    "image_url", Map.of("url", "data:" + image.mimeType() + ";base64," + image.base64())));
        }

        Map<String, Object> body = Map.of(
                "model", properties.getVisionModel(),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", content)),
                "temperature", 0.2,
                "max_tokens", properties.getVisionMaxTokens(),
                "stream", false);

        return send(body);
    }

    /**
     * 发起一次对话补全，返回纯文本结果。
     * 任何失败都抛 BusinessException(503)，调用方无需再区分具体异常类型。
     */
    public String chat(String systemPrompt, String userPrompt) {
        if (!available()) {
            throw new BusinessException(503, "AI 辅助功能未启用，请手动填写");
        }

        Map<String, Object> body = Map.of(
                "model", properties.getModel(),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)),
                "temperature", 0.7,
                "max_tokens", properties.getMaxTokens(),
                "stream", false);

        return send(body);
    }

    /** 统一的发送与异常降级出口，文本与视觉共用 */
    private String send(Map<String, Object> body) {
        try {
            ChatResponse response = restClient.post()
                    .uri("/chat/completions")
                    .header("Authorization", "Bearer " + properties.getApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(ChatResponse.class);

            String content = extractContent(response);
            if (!StringUtils.hasText(content)) {
                log.warn("AI 返回内容为空");
                throw new BusinessException(503, "AI 没有返回有效内容，请稍后重试或手动填写");
            }
            return content.trim();
        } catch (RestClientResponseException e) {
            // 上游 4xx/5xx：只记录状态码与打码后的响应体，避免密钥出现在日志里
            log.warn("AI 接口返回异常状态: {} {}", e.getStatusCode(), redact(e.getResponseBodyAsString()));
            throw new BusinessException(503, "AI 服务暂时不可用，请稍后重试或手动填写");
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("AI 调用失败: {}", e.getMessage());
            throw new BusinessException(503, "AI 服务暂时不可用，请稍后重试或手动填写");
        }
    }

    private String extractContent(ChatResponse response) {
        if (response == null || response.choices() == null || response.choices().isEmpty()) {
            return null;
        }
        ChatResponse.Choice choice = response.choices().get(0);
        return choice == null || choice.message() == null ? null : choice.message().content();
    }

    /** 把可能出现在上游回显里的密钥打成 ***，日志可查但不可用 */
    private String redact(String text) {
        if (text == null) {
            return "";
        }
        String apiKey = properties.getApiKey();
        String masked = StringUtils.hasText(apiKey) ? text.replace(apiKey, "***") : text;
        return masked.length() > 300 ? masked.substring(0, 300) + "..." : masked;
    }
}
