package cn.shu.zhulang.modules.peoplecard.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("people_card_message")
public class PeopleCardMessage {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long submissionId;
    private Long targetUserId;
    private String content;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
