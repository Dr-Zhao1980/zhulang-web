package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data @TableName("equipment_rental_approval_log")
public class EquipmentRentalApprovalLog {
    @TableId(type=IdType.AUTO) private Long id;
    private Long orderId; private Long operatorId; private String action; private String comment; private LocalDateTime createdAt;
}
