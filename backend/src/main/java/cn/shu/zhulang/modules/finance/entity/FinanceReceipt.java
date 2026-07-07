package cn.shu.zhulang.modules.finance.entity;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.time.LocalDateTime;
@Data @TableName("finance_receipt")
public class FinanceReceipt { @TableId(type=IdType.AUTO) private Long id; private Long billId; private String filePath; private String fileName; private Long uploadedBy; private LocalDateTime createdAt; }
