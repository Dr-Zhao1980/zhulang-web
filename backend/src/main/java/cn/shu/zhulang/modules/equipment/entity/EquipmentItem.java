package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDate; import java.time.LocalDateTime;
@Data @TableName("equipment_item")
public class EquipmentItem {
    @TableId(type=IdType.AUTO) private Long id;
    private Long categoryId; private String code; private String name;
    private String brand; private String model; private String status;
    private String description; private LocalDate purchaseDate;
    private Long createdBy; private LocalDateTime createdAt; private LocalDateTime updatedAt;
    @TableLogic private Integer deleted;
}
