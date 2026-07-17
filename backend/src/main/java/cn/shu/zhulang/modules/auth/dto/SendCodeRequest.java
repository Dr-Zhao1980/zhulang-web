package cn.shu.zhulang.modules.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SendCodeRequest {
    @NotBlank(message = "邮箱不能为空")
    @Email(message = "请输入有效的邮箱地址")
    private String email;

    /** REGISTER | RESET_PASSWORD */
    @NotBlank(message = "用途不能为空")
    @Pattern(regexp = "REGISTER|RESET_PASSWORD", message = "无效的验证码用途")
    private String purpose;
}
