package cn.shu.zhulang.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "zhulang.jwt")
public class JwtProperties {
    private String secret = "zhulang-platform-jwt-secret-key-2026-shu-outdoor-club";
    private long expirationMs = 86400000L;
}
