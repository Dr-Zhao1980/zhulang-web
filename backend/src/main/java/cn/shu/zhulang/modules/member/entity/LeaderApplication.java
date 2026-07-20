package cn.shu.zhulang.modules.member.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("leader_application")
public class LeaderApplication {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String reason;
    private String status;
    private Long reviewedBy;
    private String reviewNote;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
