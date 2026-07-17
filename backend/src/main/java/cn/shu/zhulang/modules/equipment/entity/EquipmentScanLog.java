package cn.shu.zhulang.modules.equipment.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data @TableName("equipment_scan_log")
public class EquipmentScanLog {
    @TableId(type=IdType.AUTO) private Long id;
    private String qrToken;
    private Long equipmentId;
    private Long userId;
    private String scanSource;
    private String ip;
    private String userAgent;
    private String verificationToken;
    private String verificationAction;
    private Long verificationOrderId;
    private LocalDateTime verificationExpiresAt;
    private LocalDateTime verificationConsumedAt;
    private LocalDateTime createdAt;
}
