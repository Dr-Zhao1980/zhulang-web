package cn.shu.zhulang.modules.minihelper.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.time.LocalDateTime;
@Data @TableName("mini_helper_group")
public class MiniHelperGroup { @TableId(type=IdType.AUTO) private Long id; private Long sessionId; private Integer groupCount; private String algorithm; private Long createdBy; private LocalDateTime createdAt; }
