package cn.shu.zhulang.modules.auth.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_email_code")
public class SysEmailCode {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String email;
    private String code;
    private String purpose;
    private Integer used;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
}
