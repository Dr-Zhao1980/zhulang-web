package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data @TableName("equipment_operation_log")
public class EquipmentOperationLog {
    @TableId(type=IdType.AUTO) private Long id;
    private Long equipmentId; private Long orderId; private Long operatorId; private String operation; private String detail; private LocalDateTime createdAt;
}
