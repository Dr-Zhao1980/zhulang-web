package cn.shu.zhulang.modules.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank(message = "邮箱不能为空")
    @Email(message = "请输入有效的邮箱地址")
    private String email;

    /** 邮箱验证码；当前默认账号密码注册模式下可留空。 */
    @Size(min = 6, max = 6, message = "验证码为6位数字")
    private String code;

    @NotBlank(message = "姓名不能为空")
    @Size(min = 2, max = 32, message = "姓名长度须在2-32个字符")
    private String realName;

    @NotBlank(message = "密码不能为空")
    @Size(min = 8, max = 64, message = "密码长度须在8-64个字符")
    private String password;

    /** MEMBER（默认）| LEADER | ADMIN */
    @Pattern(regexp = "MEMBER|LEADER|ADMIN", message = "无效的身份类型")
    private String roleType = "MEMBER";

    /** 领队/管理员注册邀请码；普通队员无需填写。 */
    @Size(max = 128, message = "邀请码长度不能超过128个字符")
    private String invitationCode;
}
