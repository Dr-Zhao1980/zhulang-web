package cn.shu.zhulang.modules.minihelper.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateSessionRequest {
    @NotNull(message = "请选择活动")
    private Long activityId;
    @Size(max = 128, message = "会话名称不能超过128个字符")
    private String name;
    @Size(max = 20000, message = "会话配置过长")
    private String configJson;
}
