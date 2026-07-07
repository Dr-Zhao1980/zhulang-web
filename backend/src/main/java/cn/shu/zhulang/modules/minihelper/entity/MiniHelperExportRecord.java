package cn.shu.zhulang.modules.minihelper.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.time.LocalDateTime;
@Data @TableName("mini_helper_export_record")
public class MiniHelperExportRecord { @TableId(type=IdType.AUTO) private Long id; private Long sessionId; private String exportType; private String filePath; private Long createdBy; private LocalDateTime createdAt; }
