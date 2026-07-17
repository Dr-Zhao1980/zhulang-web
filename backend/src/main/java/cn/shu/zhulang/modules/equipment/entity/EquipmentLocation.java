package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data @TableName("equipment_location")
public class EquipmentLocation {
    @TableId(type=IdType.AUTO) private Long id;
    private String name; private String code; private String area; private String shelf; private String description; private Integer sortOrder; private LocalDateTime createdAt; @TableLogic private Integer deleted;
}
