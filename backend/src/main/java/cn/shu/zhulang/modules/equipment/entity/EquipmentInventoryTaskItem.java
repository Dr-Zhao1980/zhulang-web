package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data @TableName("equipment_inventory_task_item")
public class EquipmentInventoryTaskItem {
    @TableId(type=IdType.AUTO) private Long id;
    private Long taskId; private Long equipmentId; private String scanResult; private String remark; private LocalDateTime scannedAt; private Long scannedBy;
}
