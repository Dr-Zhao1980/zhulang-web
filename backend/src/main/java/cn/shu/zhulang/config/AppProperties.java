package cn.shu.zhulang.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "zhulang")
public class AppProperties {

    @Value("${ZHULANG_PUBLIC_URL:}")
    private String envPublicUrl;

    private String publicUrl = "http://localhost:5173";
    private List<String> corsOrigins = new ArrayList<>(List.of(
            "http://localhost:5173",
            "http://127.0.0.1:5173"
    ));

    @PostConstruct
    public void applyEnvOverrides() {
        if (envPublicUrl != null && !envPublicUrl.isBlank()) {
            publicUrl = envPublicUrl.trim();
            addCorsOrigin(publicUrl);
            // 同时允许不带端口的同 host 访问
            if (publicUrl.contains(":8090")) {
                addCorsOrigin(publicUrl.replace(":8090", ":5173"));
            }
        }
    }

    private void addCorsOrigin(String origin) {
        if (origin != null && !origin.isBlank() && !corsOrigins.contains(origin)) {
            corsOrigins.add(origin);
        }
    }
}
