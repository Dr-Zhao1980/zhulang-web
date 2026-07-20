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

    /** 社团花名；留空时使用真实姓名。 */
    @Size(max = 64, message = "花名不能超过64个字符")
    private String nickname;

    @Pattern(regexp = "男|女|其他|未设置", message = "性别仅支持男、女、其他或未设置")
    private String gender;

    /** 个性签名；留空时使用逐浪默认签名。 */
    @Size(max = 255, message = "个性签名不能超过255个字符")
    private String signature;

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
