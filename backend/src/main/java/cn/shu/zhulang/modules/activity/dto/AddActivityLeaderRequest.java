package cn.shu.zhulang.modules.activity.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AddActivityLeaderRequest {
    @NotNull(message = "请选择领队")
    private Long userId;
    private String gender;
}
