package cn.shu.zhulang.modules.member.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class LeaderApplicationReviewRequest {
    @Size(max = 500, message = "审核备注不能超过500个字符")
    private String reviewNote;
}
