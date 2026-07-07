package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data @TableName("equipment_borrow_record")
public class EquipmentBorrowRecord {
    @TableId(type=IdType.AUTO) private Long id;
    private Long equipmentId; private Long userId; private Long activityId;
    private LocalDateTime borrowTime; private LocalDateTime expectedReturnTime;
    private LocalDateTime actualReturnTime; private String status; private String remark;
    private LocalDateTime createdAt;
}
