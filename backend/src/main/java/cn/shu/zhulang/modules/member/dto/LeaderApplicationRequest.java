package cn.shu.zhulang.modules.member.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class LeaderApplicationRequest {
    @Size(max = 500, message = "申请理由不能超过500个字符")
    private String reason;
}
