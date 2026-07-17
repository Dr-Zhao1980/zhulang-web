package cn.shu.zhulang.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "zhulang")
public class AppProperties {

    @Value("${ZHULANG_PUBLIC_URL:}")
    private String envPublicUrl;

    @Value("${ZHULANG_PUBLIC_HOST:}")
    private String envPublicHost;

    private String publicUrl = "http://localhost:5173";
    private List<String> corsOrigins = new ArrayList<>(List.of(
            "http://localhost:5173",
            "http://127.0.0.1:5173"
    ));
    private List<String> corsOriginPatterns = new ArrayList<>(List.of(
            "http://localhost:*",
            "http://127.0.0.1:*",
            "http://*.cpolar.top",
            "https://*.cpolar.top",
            "http://*.cpolar.cn",
            "https://*.cpolar.cn"
    ));

    @PostConstruct
    public void applyEnvOverrides() {
        addDefaultCorsOriginPatterns();
        if (envPublicUrl != null && !envPublicUrl.isBlank()) {
            publicUrl = envPublicUrl.trim();
            addCorsOrigin(publicUrl);
            extractHostPatterns(publicUrl);
            if (publicUrl.contains(":8090")) {
                addCorsOrigin(publicUrl.replace(":8090", ":5173"));
            }
        }
        if (envPublicHost != null && !envPublicHost.isBlank()) {
            String host = envPublicHost.trim();
            addCorsOriginPattern("http://" + host + ":*");
            addCorsOriginPattern("https://" + host + ":*");
        }
    }

    private void addDefaultCorsOriginPatterns() {
        addCorsOriginPattern("http://localhost:*");
        addCorsOriginPattern("http://127.0.0.1:*");
        addCorsOriginPattern("http://10.*.*.*:*");
        addCorsOriginPattern("http://*.cpolar.top");
        addCorsOriginPattern("https://*.cpolar.top");
        addCorsOriginPattern("http://*.*.cpolar.top");
        addCorsOriginPattern("https://*.*.cpolar.top");
        addCorsOriginPattern("http://*.r30.cpolar.top");
        addCorsOriginPattern("https://*.r30.cpolar.top");
        addCorsOriginPattern("http://*.cpolar.cn");
        addCorsOriginPattern("https://*.cpolar.cn");
        addCorsOriginPattern("http://*.*.cpolar.cn");
        addCorsOriginPattern("https://*.*.cpolar.cn");
    }

    public List<String> resolvedCorsOrigins() {
        return new ArrayList<>(corsOrigins);
    }

    public List<String> resolvedCorsOriginPatterns() {
        return new ArrayList<>(corsOriginPatterns);
    }

    private void extractHostPatterns(String url) {
        try {
            URI uri = URI.create(url);
            if (uri.getHost() != null) {
                addCorsOriginPattern("http://" + uri.getHost() + ":*");
                addCorsOriginPattern("https://" + uri.getHost() + ":*");
            }
        } catch (Exception ignored) {}
    }

    private void addCorsOrigin(String origin) {
        if (origin != null && !origin.isBlank() && !corsOrigins.contains(origin)) {
            corsOrigins.add(origin);
        }
    }

    private void addCorsOriginPattern(String pattern) {
        if (pattern != null && !pattern.isBlank() && !corsOriginPatterns.contains(pattern)) {
            corsOriginPatterns.add(pattern);
        }
    }
}
