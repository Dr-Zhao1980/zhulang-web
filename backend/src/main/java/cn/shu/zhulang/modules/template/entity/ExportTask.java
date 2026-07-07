package cn.shu.zhulang.modules.template.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.time.LocalDateTime;
@Data @TableName("export_task")
public class ExportTask { @TableId(type=IdType.AUTO) private Long id; private String taskType; private String status; private String filePath; private String params; private Long createdBy; private LocalDateTime createdAt; private LocalDateTime finishedAt; }
