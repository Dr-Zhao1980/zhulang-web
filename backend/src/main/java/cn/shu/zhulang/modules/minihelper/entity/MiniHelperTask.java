package cn.shu.zhulang.modules.minihelper.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.time.LocalDateTime;
@Data @TableName("mini_helper_task")
public class MiniHelperTask { @TableId(type=IdType.AUTO) private Long id; private Long sessionId; private String title; private String description; private Long assigneeId; private String status; private LocalDateTime dueTime; private LocalDateTime createdAt; private LocalDateTime updatedAt; @TableLogic private Integer deleted; }
