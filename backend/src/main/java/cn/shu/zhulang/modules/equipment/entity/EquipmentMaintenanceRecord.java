package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data @TableName("equipment_maintenance_record")
public class EquipmentMaintenanceRecord {
    @TableId(type=IdType.AUTO) private Long id;
    private Long equipmentId; private String maintenanceType; private String description; private BigDecimal cost; private String status; private Long operatorId; private LocalDateTime startedAt; private LocalDateTime finishedAt; private String beforePhoto; private String afterPhoto;
}
