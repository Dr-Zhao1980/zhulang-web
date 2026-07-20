package cn.shu.zhulang.modules.peoplecard.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class PeopleCardSaveRequest {
    @NotBlank(message = "人物贴显示名不能为空")
    @Size(max = 64, message = "人物贴显示名不能超过64个字符")
    private String displayName;

    @Size(max = 10000, message = "给大家的话不能超过10000个字符")
    private String messageToAll;

    @Valid
    @Size(max = 500, message = "单次最多提交500条成员寄语")
    private List<PeopleCardMessageRequest> messages = new ArrayList<>();
}
