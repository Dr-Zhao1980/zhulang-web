package cn.shu.zhulang.modules.mail.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.mail.dto.MailSettingsVO;
import cn.shu.zhulang.modules.mail.entity.SysMailLog;
import cn.shu.zhulang.modules.mail.mapper.SysMailLogMapper;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Properties;

@Slf4j
@Service
@RequiredArgsConstructor
public class MailSendService {

    private final MailConfigService configService;
    private final SysMailLogMapper mailLogMapper;

    public void sendVerificationCode(String to, String code, String purpose) {
        if (!configService.isSmtpReady()) {
            throw new BusinessException(
                    "邮件服务未配置，无法发送到您的邮箱。请管理员在「系统管理 → 邮件配置」中设置 QQ 邮箱 SMTP 授权码。");
        }
        String subject = "REGISTER".equals(purpose)
                ? "【逐浪户外】注册验证码"
                : "【逐浪户外】密码重置验证码";
        send(to, subject, buildVerifyCodeHtml(code), "VERIFY_CODE");
    }

    public void sendTest(String to) {
        if (!configService.isSmtpReady()) {
            throw new BusinessException("请先配置 SMTP 后再测试");
        }
        MailSettingsVO cfg = configService.resolved();
        String html = """
                <div style="font-family:sans-serif;max-width:480px;margin:0 auto;padding:24px">
                  <h2 style="color:#1a5276">逐浪户外 · 邮件测试</h2>
                  <p>如果您收到此邮件，说明邮件系统配置正确。</p>
                  <p style="color:#666;font-size:13px">发件地址：%s</p>
                </div>
                """.formatted(cfg.getFromEmail());
        send(to, "【逐浪户外】邮件系统测试", html, "TEST");
    }

    public void send(String to, String subject, String html, String templateCode) {
        MailSettingsVO cfg = configService.resolved();
        SysMailLog logRow = new SysMailLog();
        logRow.setToEmail(to);
        logRow.setSubject(subject);
        logRow.setTemplateCode(templateCode);
        logRow.setCreatedAt(LocalDateTime.now());

        try {
            JavaMailSenderImpl sender = buildSender(cfg);
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            String from = cfg.getFromEmail().isBlank() ? cfg.getSmtpUsername() : cfg.getFromEmail();
            helper.setFrom(from, cfg.getFromName());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            sender.send(message);
            logRow.setStatus("SENT");
            mailLogMapper.insert(logRow);
            log.info("邮件已发送至 {} [{}]", to, templateCode);
        } catch (Exception e) {
            logRow.setStatus("FAILED");
            logRow.setErrorMessage(e.getMessage());
            mailLogMapper.insert(logRow);
            log.error("邮件发送失败 {} -> {}", to, e.getMessage(), e);
            throw new BusinessException("邮件发送失败: " + simplifyError(e));
        }
    }

    private JavaMailSenderImpl buildSender(MailSettingsVO cfg) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(cfg.getSmtpHost());
        sender.setPort(cfg.getSmtpPort());
        sender.setUsername(cfg.getSmtpUsername());
        sender.setPassword(configService.getPassword());
        sender.setDefaultEncoding(StandardCharsets.UTF_8.name());

        Properties props = sender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.connectiontimeout", "15000");
        props.put("mail.smtp.timeout", "15000");
        props.put("mail.smtp.writetimeout", "15000");

        if (cfg.isSmtpSsl() || cfg.getSmtpPort() == 465) {
            props.put("mail.smtp.ssl.enable", "true");
            props.put("mail.smtp.ssl.trust", cfg.getSmtpHost());
            props.put("mail.smtp.socketFactory.port", String.valueOf(cfg.getSmtpPort()));
            props.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
            props.put("mail.smtp.socketFactory.fallback", "false");
            props.put("mail.smtp.starttls.enable", "false");
        } else {
            props.put("mail.smtp.starttls.enable", "true");
            props.put("mail.smtp.starttls.required", "true");
        }
        return sender;
    }

    private String simplifyError(Exception e) {
        String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        if (msg.contains("535") || msg.contains("Authentication")) {
            return "SMTP 认证失败，请检查邮箱授权码是否正确（QQ 邮箱需使用授权码，非登录密码）";
        }
        return msg.length() > 120 ? msg.substring(0, 120) + "..." : msg;
    }

    private String buildVerifyCodeHtml(String code) {
        return """
                <div style="font-family:'Segoe UI',sans-serif;max-width:480px;margin:0 auto;padding:32px 24px;background:#f8fafc;border-radius:12px">
                  <div style="text-align:center;margin-bottom:24px">
                    <h2 style="color:#1a5276;margin:0">逐浪户外</h2>
                    <p style="color:#64748b;font-size:12px;margin:8px 0 0;letter-spacing:0.1em">TIME FOR DEPARTURE</p>
                  </div>
                  <p style="color:#334155">您的验证码为：</p>
                  <p style="font-size:32px;font-weight:bold;letter-spacing:8px;color:#2471a3;text-align:center;margin:24px 0">%s</p>
                  <p style="color:#64748b;font-size:13px;text-align:center">验证码 10 分钟内有效，请勿泄露给他人。</p>
                </div>
                """.formatted(code);
    }
}
