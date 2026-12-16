package com.studyflow.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * JWT 鉴权过滤器：
 * - 优先取 Authorization: Bearer xxx（axios 拦截器统一带）
 * - 兼容 ?token=xxx 查询参数（/uploads 的 iframe、下载链接无法带请求头）
 * 校验通过后写入 SecurityContext，principal 为 userId。
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    public JwtAuthFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String token = extractToken(request);
        if (token != null && !token.isEmpty()) {
            Claims claims = jwtService.parse(token);
            if (claims != null) {
                Object userIdClaim = claims.get("user_id");
                String userId = userIdClaim == null ? null : String.valueOf(userIdClaim);
                if (userId != null && !userId.isEmpty()) {
                    UsernamePasswordAuthenticationToken auth =
                            new UsernamePasswordAuthenticationToken(userId, token, List.of());
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
        }
        chain.doFilter(request, response);
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7).trim();
        }
        // iframe / <a download> / fetch 无法统一带请求头，走 query 参数兜底
        return request.getParameter("token");
    }
}
