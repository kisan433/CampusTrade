package com.example.campus.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * AI 图片识别入参：卖家上传的商品图片地址（/uploads/xxx）。
 *
 * 只传本站上传接口产出的路径，服务端据此读取本地文件，
 * 不接受外部 URL——否则就变成了 SSRF 跳板（SRS 27.2 / 计划书 17.4）。
 */
@Data
public class AiImageRecognizeRequest {

    @NotEmpty(message = "请先上传商品图片")
    @Size(max = 5, message = "一次最多识别 5 张图片")
    private List<String> imageUrls;
}
