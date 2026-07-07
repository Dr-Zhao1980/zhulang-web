package cn.shu.zhulang.modules.minihelper.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data;
@Data @TableName("mini_helper_pairing_result")
public class MiniHelperPairingResult { @TableId(type=IdType.AUTO) private Long id; private Long batchId; private Long userId; private Long partnerId; }
