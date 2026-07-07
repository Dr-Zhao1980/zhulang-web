package cn.shu.zhulang.modules.minihelper.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.time.LocalDateTime;
@Data @TableName("mini_helper_pairing_batch")
public class MiniHelperPairingBatch { @TableId(type=IdType.AUTO) private Long id; private Long sessionId; private String pairingType; private Long createdBy; private LocalDateTime createdAt; }
