package cn.shu.zhulang.modules.minihelper.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class GenerateGroupsRequest {
    @NotNull(message = "助手会话不能为空")
    private Long sessionId;
    @Min(value = 2, message = "分组数至少为2")
    @Max(value = 100, message = "分组数不能超过100")
    private int groupCount;
}
