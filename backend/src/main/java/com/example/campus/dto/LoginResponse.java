package com.example.campus.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class LoginResponse {

    private String token;

    private Long userId;

    private String username;

    private String nickname;

    private String role;

    private String avatar;
}
