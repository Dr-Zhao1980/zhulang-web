package cn.shu.zhulang.modules.equipment.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("equipment_qr_batch")
public class EquipmentQrBatch {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long categoryId;
    private Integer quantity;
    private String codePrefix;
    private String namePrefix;
    private String remark;
    private String status;
    private Long createdBy;
    private LocalDateTime createdAt;
}
