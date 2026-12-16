package com.studyflow.controller;

import com.studyflow.dto.LoginRequest;
import com.studyflow.dto.MeResponse;
import com.studyflow.dto.RegisterRequest;
import com.studyflow.dto.TokenResponse;
import com.studyflow.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public TokenResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return authService.login(request, clientIp(httpRequest));
    }

    /**
     * 前端调用方式为 GET /api/auth/me?token=xxx，必须支持 query 参数。
     */
    @GetMapping("/me")
    public MeResponse me(@RequestParam("token") String token) {
        return authService.me(token);
    }

    /** 限流键的 IP 部分：Nginx 反代时取 X-Forwarded-For 第一个 IP，否则取直连地址。 */
    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        String ip = forwarded == null || forwarded.isEmpty()
                ? request.getRemoteAddr()
                : forwarded.split(",")[0].trim();
        return ip + "|" + (request.getParameter("username") == null ? "" : request.getParameter("username"));
    }
}
