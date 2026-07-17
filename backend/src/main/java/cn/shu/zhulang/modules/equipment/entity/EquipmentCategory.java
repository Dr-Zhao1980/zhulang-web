package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data @TableName("equipment_category")
public class EquipmentCategory {
    @TableId(type=IdType.AUTO) private Long id;
    private Long parentId;
    private Integer level;
    private String name;
    private String codePrefix;
    private String description;
    private String rentalType;
    private BigDecimal depositAmount;
    private BigDecimal dailyRent;
    private Integer requireApproval;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    @TableLogic private Integer deleted;
}
