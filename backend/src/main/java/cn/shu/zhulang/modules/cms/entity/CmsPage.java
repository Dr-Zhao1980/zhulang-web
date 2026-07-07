package cn.shu.zhulang.modules.cms.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("cms_page")
public class CmsPage {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String slug;
    private String title;
    private String content;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
