package com.studyflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.studyflow.common.ApiException;
import com.studyflow.dto.LoginRequest;
import com.studyflow.dto.MeResponse;
import com.studyflow.dto.RegisterRequest;
import com.studyflow.dto.TokenResponse;
import com.studyflow.entity.User;
import com.studyflow.mapper.UserMapper;
import com.studyflow.security.JwtService;
import com.studyflow.security.LoginRateLimiter;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class AuthService {

    private final UserMapper userMapper;
    private final JwtService jwtService;
    private final LoginRateLimiter rateLimiter;
    private final boolean allowRegister;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(10);

    public AuthService(UserMapper userMapper,
                       JwtService jwtService,
                       LoginRateLimiter rateLimiter,
                       @Value("${studyflow.auth.allow-register:false}") boolean allowRegister) {
        this.userMapper = userMapper;
        this.jwtService = jwtService;
        this.rateLimiter = rateLimiter;
        this.allowRegister = allowRegister;
    }

    public TokenResponse register(RegisterRequest request) {
        // 单用户系统：注册默认关闭（ALLOW_REGISTER=false）；
        // 例外：用户表为空时允许注册一次，用于全新部署建第一个账号
        if (!allowRegister && userMapper.selectCount(null) > 0) {
            throw new ApiException(403, "注册已关闭");
        }
        Long existing = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, request.username()));
        if (existing != null && existing > 0) {
            throw new ApiException(400, "用户名已存在");
        }

        User user = new User();
        user.setId("user-" + shortUuid());
        user.setUsername(request.username());
        // 新账号一律 BCrypt（自带盐、可调强度）；旧 SHA-256 账号在登录时自动升级
        user.setPasswordHash(encoder.encode(request.password()));
        user.setEmail(request.email());
        user.setCreatedAt(LocalDateTime.now());

        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException ex) {
            throw new ApiException(400, "用户名已存在");
        }
        return tokenResponse(user);
    }

    public TokenResponse login(LoginRequest request, String clientIp) {
        // 限流键 = IP + 用户名：不同账号互不影响，同一个账号被爆破也不波及其他用户
        String clientKey = clientIp + "|" + request.username();
        rateLimiter.check(clientKey);
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, request.username()));
        if (user == null || !passwordMatches(user, request.password())) {
            rateLimiter.onFailure(clientKey);
            throw new ApiException(401, "用户名或密码错误");
        }
        rateLimiter.onSuccess(clientKey);
        return tokenResponse(user);
    }

    public MeResponse me(String token) {
        Claims claims = jwtService.parse(token);
        if (claims == null) {
            throw new ApiException(401, "无效的 token");
        }
        Object userIdClaim = claims.get("user_id");
        String userId = userIdClaim == null ? null : String.valueOf(userIdClaim);
        User user = userId == null ? null : userMapper.selectById(userId);
        if (user == null) {
            throw new ApiException(404, "用户不存在");
        }
        return new MeResponse(user.getId(), user.getUsername(), user.getEmail());
    }

    private TokenResponse tokenResponse(User user) {
        String token = jwtService.createToken(user.getId(), user.getUsername());
        return new TokenResponse(token, "bearer", user.getId(), user.getUsername());
    }

    /**
     * 密码校验 + 无感升级：
     * - 旧库是 SHA-256 无盐 hash，校验通过后当场改存 BCrypt
     * - 新库是 BCrypt（$2 开头），直接 matches
     */
    private boolean passwordMatches(User user, String plainPassword) {
        String storedHash = user.getPasswordHash();
        if (storedHash == null || storedHash.isEmpty()) {
            return false;
        }
        if (storedHash.startsWith("$2")) {
            return encoder.matches(plainPassword, storedHash);
        }
        byte[] expected = sha256Hex(plainPassword).getBytes(StandardCharsets.US_ASCII);
        byte[] actual = storedHash.getBytes(StandardCharsets.US_ASCII);
        boolean ok = MessageDigest.isEqual(expected, actual);
        if (ok) {
            user.setPasswordHash(encoder.encode(plainPassword));
            userMapper.updateById(user);
        }
        return ok;
    }

    private static String sha256Hex(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("JVM 不支持 SHA-256", ex);
        }
    }

    private static String shortUuid() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }
}
