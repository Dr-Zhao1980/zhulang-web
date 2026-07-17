package cn.shu.zhulang.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "zhulang.jwt")
public class JwtProperties {
    private String secret = "";
    private long expirationMs = 86400000L;
}
