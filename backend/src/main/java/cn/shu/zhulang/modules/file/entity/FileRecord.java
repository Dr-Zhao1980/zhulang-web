package cn.shu.zhulang.modules.file.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.time.LocalDateTime;
@Data @TableName("file_record")
public class FileRecord { @TableId(type=IdType.AUTO) private Long id; private String originalName; private String storedName; private String filePath; private Long fileSize; private String mimeType; private String module; private Long refId; private Long uploadedBy; private LocalDateTime createdAt; @TableLogic private Integer deleted; }
