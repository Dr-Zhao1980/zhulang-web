package cn.shu.zhulang.modules.minihelper.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ExportRequest {
    @NotNull(message = "助手会话不能为空")
    private Long sessionId;
    private String exportType;
}
