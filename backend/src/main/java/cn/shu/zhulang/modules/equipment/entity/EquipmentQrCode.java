package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data @TableName("equipment_qr_code")
public class EquipmentQrCode {
    @TableId(type=IdType.AUTO) private Long id;
    private Long equipmentId; private String qrToken; private String qrUrl;
    private Integer bound; private LocalDateTime boundAt; private LocalDateTime createdAt;
    @TableLogic private Integer deleted;
}
