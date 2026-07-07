package cn.shu.zhulang.modules.cms.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("cms_banner")
public class CmsBanner {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String title;
    private String imageUrl;
    private String linkUrl;
    private Integer sortOrder;
    private Integer enabled;
    private LocalDateTime createdAt;
    @TableLogic
    private Integer deleted;
}
