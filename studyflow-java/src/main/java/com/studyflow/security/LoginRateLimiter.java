package com.studyflow.security;

import com.studyflow.common.ApiException;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录限流：同一 IP+用户名 连续失败 5 次后锁定 15 分钟，成功登录即清零。
 * 单机内存实现；上公网前这是防暴力破解的最低保障。
 */
@Component
public class LoginRateLimiter {

    private static final int MAX_FAILURES = 5;
    private static final long LOCK_MILLIS = 15 * 60_000L;

    private record Slot(int failures, long lockedUntil) {
    }

    private final Map<String, Slot> attempts = new ConcurrentHashMap<>();

    /** 登录前检查：处于锁定期直接拒绝。 */
    public void check(String key) {
        Slot slot = attempts.get(key);
        if (slot == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (slot.lockedUntil() > now) {
            long minutes = Math.max(1, (slot.lockedUntil() - now) / 60_000L);
            throw new ApiException(429, "登录尝试次数过多，请 " + minutes + " 分钟后再试");
        }
        if (slot.lockedUntil() > 0 && slot.lockedUntil() <= now) {
            attempts.remove(key);
        }
    }

    /** 登录失败：累计失败次数，达到阈值进入锁定期。 */
    public void onFailure(String key) {
        Slot slot = attempts.get(key);
        int failures = (slot == null ? 0 : slot.failures()) + 1;
        long lockedUntil = failures >= MAX_FAILURES
                ? System.currentTimeMillis() + LOCK_MILLIS
                : 0L;
        attempts.put(key, new Slot(failures, lockedUntil));
    }

    /** 登录成功：清空计数。 */
    public void onSuccess(String key) {
        attempts.remove(key);
    }
}
