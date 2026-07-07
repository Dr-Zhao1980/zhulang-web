package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data @TableName("equipment_category")
public class EquipmentCategory {
    @TableId(type=IdType.AUTO) private Long id;
    private String name; private String description; private Integer sortOrder;
    private LocalDateTime createdAt; @TableLogic private Integer deleted;
}
