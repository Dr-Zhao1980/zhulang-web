package cn.shu.zhulang.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "zhulang.file")
public class FileProperties {
    private String uploadDir = "../data/uploads";
    private String exportDir = "../data/exports";
}
