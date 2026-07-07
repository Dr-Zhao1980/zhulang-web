package cn.shu.zhulang.modules.template.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.time.LocalDateTime;
@Data @TableName("template_definition")
public class TemplateDefinition { @TableId(type=IdType.AUTO) private Long id; private String code; private String name; private String templateType; private String contentTemplate; private String outputFormat; private Integer enabled; private LocalDateTime createdAt; @TableLogic private Integer deleted; }
