package cn.shu.zhulang.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "zhulang.qrcode")
public class QrCodeProperties {
    private String baseUrl = "http://localhost:5173/equipment/scan";
}
