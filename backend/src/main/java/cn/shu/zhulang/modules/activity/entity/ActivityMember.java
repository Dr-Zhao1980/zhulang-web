package cn.shu.zhulang.modules.activity.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("activity_member")
public class ActivityMember {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long activityId;
    private Long userId;
    private String status;
    private String gender;
    private Long addedBy;
    private LocalDateTime registeredAt;
    private LocalDateTime updatedAt;
}
