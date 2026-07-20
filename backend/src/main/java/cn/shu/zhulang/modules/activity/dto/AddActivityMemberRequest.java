package cn.shu.zhulang.modules.activity.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AddActivityMemberRequest {
    @NotNull(message = "请选择队员")
    private Long userId;
    private String gender;
}
