package com.gs.fitgo.common.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 生产环境安全守卫：仅在 prod profile 激活时 fail-fast，杜绝弱配置带病上线。
 * <ul>
 *   <li>禁止 stub 短信通道（否则验证码明文可拿、任意手机号可登录）；允许 console 演示通道，
 *       仅把验证码写到服务端日志、不回显给前端，需服务端管理员查看日志完成演示注册</li>
 *   <li>禁止 devCode 明文回显</li>
 *   <li>禁止 JWT / AES 使用源码内的公开默认密钥</li>
 * </ul>
 * dev / test 环境完全放行，不影响本地联调与单元测试。
 */
@Component
public class ProdSecurityGuard {
    /** 与 dev 配置中的联调默认值逐字一致，生产出现即视为未配置。 */
    private static final String DEFAULT_JWT_SECRET = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=";
    private static final String DEFAULT_AES_KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    private static final String DEFAULT_ADMIN_PASSWORD_HASH = "$2a$10$ApGnyGjS9PL0bMFbUVdZpO2VY9swNbvJ8KZ7iH4Pg/c4P49qDxQW.";

    private final Environment env;
    private final String smsChannel;
    private final boolean devCodeEnabled;
    private final String jwtSecret;
    private final String aesKey;
    private final String adminPasswordHash;

    /** 兼容旧的单测构造方式：不校验管理员哈希（视为已配置）。 */
    public ProdSecurityGuard(Environment env, String smsChannel, boolean devCodeEnabled,
                             String jwtSecret, String aesKey) {
        this(env, smsChannel, devCodeEnabled, jwtSecret, aesKey, "test-admin-hash");
    }

    @org.springframework.beans.factory.annotation.Autowired
    public ProdSecurityGuard(Environment env,
                             @Value("${fitgo.sms.channel:stub}") String smsChannel,
                             @Value("${fitgo.sms.dev-code-enabled:false}") boolean devCodeEnabled,
                             @Value("${fitgo.jwt.secret:}") String jwtSecret,
                             @Value("${fitgo.aes.key:}") String aesKey,
                             @Value("${fitgo.admin.password-hash:}") String adminPasswordHash) {
        this.env = env;
        this.smsChannel = smsChannel;
        this.devCodeEnabled = devCodeEnabled;
        this.jwtSecret = jwtSecret;
        this.aesKey = aesKey;
        this.adminPasswordHash = adminPasswordHash;
    }

    @PostConstruct
    public void verify() {
        boolean prod = env != null && env.acceptsProfiles(org.springframework.core.env.Profiles.of("prod"));
        if (!prod) return;
        if ("stub".equalsIgnoreCase(smsChannel)) {
            throw new IllegalStateException("[prod] 禁止 stub 短信通道：请设置 SMS_CHANNEL 为真实通道并配置 SMS_GATEWAY_URL");
        }
        if (devCodeEnabled) {
            throw new IllegalStateException("[prod] 禁止 devCode 明文回显：SMS_DEV_CODE 必须为 false");
        }
        if (jwtSecret == null || jwtSecret.isBlank() || jwtSecret.equals(DEFAULT_JWT_SECRET)) {
            throw new IllegalStateException("[prod] JWT_SECRET 未配置或使用了公开默认值，请设置高强度随机密钥");
        }
        if (aesKey == null || aesKey.isBlank() || aesKey.equals(DEFAULT_AES_KEY)) {
            throw new IllegalStateException("[prod] AES_KEY 未配置或使用了公开默认值，请设置高强度随机密钥");
        }
        if (adminPasswordHash == null || adminPasswordHash.isBlank()
                || adminPasswordHash.equals(DEFAULT_ADMIN_PASSWORD_HASH)) {
            throw new IllegalStateException("[prod] ADMIN_PASSWORD_HASH 未配置或使用了公开默认值，请设置管理员密码哈希");
        }
    }
}
