package cn.shu.zhulang.modules.peoplecard.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PeopleCardMessageRequest {
    @NotNull(message = "寄语目标成员不能为空")
    private Long targetUserId;

    @Size(max = 10000, message = "单条人物贴寄语不能超过10000个字符")
    private String content;
}
