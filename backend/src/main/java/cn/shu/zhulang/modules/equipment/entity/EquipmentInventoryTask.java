package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data @TableName("equipment_inventory_task")
public class EquipmentInventoryTask {
    @TableId(type=IdType.AUTO) private Long id;
    private String taskName; private String taskType; private Long categoryId; private Long activityId; private String status; private Long createdBy; private LocalDateTime createdAt; private LocalDateTime finishedAt;
}
