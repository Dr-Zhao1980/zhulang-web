package cn.shu.zhulang.modules.mail.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_mail_log")
public class SysMailLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String toEmail;
    private String subject;
    private String templateCode;
    private String status;
    private String errorMessage;
    private LocalDateTime createdAt;
}
