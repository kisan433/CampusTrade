package com.example.campus.service;

import org.springframework.web.multipart.MultipartFile;

public interface FileService {

    /**
     * 保存商品图片，返回可直接用于 img src 的访问路径，如 /uploads/xxx.jpg。
     */
    String uploadImage(MultipartFile file);
}
