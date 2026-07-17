package cn.shu.zhulang.modules.mail.dto;

import lombok.Data;

@Data
public class MailSettingsVO {
    private boolean enabled;
    private boolean devMode;
    private String provider;
    private String smtpHost;
    private int smtpPort;
    private String smtpUsername;
    /** 是否已配置密码（不返回明文） */
    private boolean passwordConfigured;
    private boolean smtpAuth;
    private boolean smtpSsl;
    private boolean smtpStarttls;
    private String fromEmail;
    private String fromName;
    private String domain;
    /** 当前实际发送模式 */
    private String sendMode;
}
