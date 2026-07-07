package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data @TableName("equipment_qr_export_batch")
public class EquipmentQrExportBatch {
    @TableId(type=IdType.AUTO) private Long id;
    private String exportType; private String filePath; private Integer itemCount;
    private String status; private Long createdBy; private LocalDateTime createdAt;
}
