package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data @TableName("equipment_rental_order_item")
public class EquipmentRentalOrderItem {
    @TableId(type=IdType.AUTO) private Long id;
    private Long orderId; private Long equipmentId; private Long categoryId; private String itemName; private String status; private Long replacedEquipmentId; private String remark;
}
