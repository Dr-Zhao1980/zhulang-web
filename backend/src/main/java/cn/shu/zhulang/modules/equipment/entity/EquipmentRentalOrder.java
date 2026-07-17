package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data @TableName("equipment_rental_order")
public class EquipmentRentalOrder {
    @TableId(type=IdType.AUTO) private Long id;
    private String orderNo; private String rentalType; private Long applicantId; private Long activityId; private Long packageId; private String status; private String purpose; private String remark; private LocalDateTime plannedPickupTime; private LocalDateTime plannedReturnTime; private LocalDateTime actualPickupTime; private LocalDateTime actualReturnTime; private Long approvedBy; private LocalDateTime approvedAt; private String rejectReason; private LocalDateTime createdAt; private LocalDateTime updatedAt; @TableLogic private Integer deleted;
}
