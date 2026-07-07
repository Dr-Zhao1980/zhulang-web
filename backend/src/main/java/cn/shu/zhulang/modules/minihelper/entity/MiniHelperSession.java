package cn.shu.zhulang.modules.minihelper.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.time.LocalDateTime;
@Data @TableName("mini_helper_session")
public class MiniHelperSession { @TableId(type=IdType.AUTO) private Long id; private Long activityId; private String name; private String configJson; private String status; private Long createdBy; private LocalDateTime createdAt; private LocalDateTime updatedAt; @TableLogic private Integer deleted; }
