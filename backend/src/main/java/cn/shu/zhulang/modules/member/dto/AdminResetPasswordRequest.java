package cn.shu.zhulang.modules.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AdminResetPasswordRequest {
    @NotBlank(message = "新临时密码不能为空")
    @Size(min = 8, max = 64, message = "新临时密码长度须在8-64个字符")
    private String newPassword;
}
