package cn.shu.zhulang.modules.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateMemberProfileRequest {
    @NotBlank(message = "姓名不能为空")
    @Size(max = 64, message = "姓名不能超过64个字符")
    private String realName;

    /** 留空时回退为真实姓名。 */
    @Size(max = 64, message = "花名不能超过64个字符")
    private String nickname;

    @Pattern(regexp = "男|女|其他|未设置", message = "性别仅支持男、女、其他或未设置")
    private String gender;

    @Size(max = 255, message = "个性签名不能超过255个字符")
    private String signature;
}
