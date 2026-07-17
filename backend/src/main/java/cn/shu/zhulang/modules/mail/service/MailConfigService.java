package cn.shu.zhulang.modules.mail.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.mail.dto.MailSettingsVO;
import cn.shu.zhulang.modules.mail.entity.SysMailConfig;
import cn.shu.zhulang.modules.mail.mapper.SysMailConfigMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class MailConfigService {

    private final SysMailConfigMapper configMapper;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    @Value("${MAIL_HOST:}")
    private String envHost;
    @Value("${MAIL_PORT:465}")
    private String envPort;
    @Value("${MAIL_USERNAME:}")
    private String envUsername;
    @Value("${MAIL_PASSWORD:}")
    private String envPassword;
    @Value("${MAIL_FROM:}")
    private String envFrom;
    @Value("${MAIL_ENABLED:}")
    private String envEnabled;
    @Value("${MAIL_DEV_MODE:}")
    private String envDevMode;
    @Value("${MAIL_DOMAIN:}")
    private String envDomain;

    @PostConstruct
    public void init() {
        reload();
        applyEnvBootstrap();
        log.info("邮件系统: sendMode={}, from={}", resolved().getSendMode(), resolved().getFromEmail());
    }

    public void reload() {
        cache.clear();
        List<SysMailConfig> rows = configMapper.selectList(null);
        for (SysMailConfig row : rows) {
            if (row.getConfigKey() != null && row.getConfigValue() != null) {
                cache.put(row.getConfigKey(), row.getConfigValue());
            }
        }
    }

    private void applyEnvBootstrap() {
        if (envHost != null && !envHost.isBlank()) upsert("mail.smtp_host", envHost.trim());
        if (envPort != null && !envPort.isBlank()) upsert("mail.smtp_port", envPort.trim());
        if (envUsername != null && !envUsername.isBlank()) upsert("mail.smtp_username", envUsername.trim());
        if (envFrom != null && !envFrom.isBlank()) upsert("mail.from_email", envFrom.trim());
        if (envDomain != null && !envDomain.isBlank()) upsert("mail.domain", envDomain.trim());
        if (envPassword != null && !envPassword.isBlank()) upsert("mail.smtp_password", envPassword.trim());
        if ("true".equalsIgnoreCase(envEnabled)) {
            upsert("mail.enabled", "true");
            upsert("mail.dev_mode", "false");
        }
        if ("false".equalsIgnoreCase(envDevMode)) upsert("mail.dev_mode", "false");
        if ("true".equalsIgnoreCase(envDevMode)) upsert("mail.dev_mode", "true");
        reload();
    }

    /** 一键配置本地 PMail 自建邮服（127.0.0.1:587） */
    public void setupPmailLocal(String mailAccount, String password, String fromPrefix) {
        if (mailAccount == null || !mailAccount.contains("@")) {
            throw new BusinessException("请填写完整邮箱地址，如 zhulang@mail.yourdomain.com");
        }
        if (password == null || password.isBlank()) {
            throw new BusinessException("请填写 PMail 中创建的邮箱密码");
        }
        String prefix = (fromPrefix == null || fromPrefix.isBlank()) ? "zhulang" : fromPrefix.trim();
        String domain = mailAccount.substring(mailAccount.indexOf('@') + 1);
        upsert("mail.provider", "PMAIL");
        upsert("mail.smtp_host", "127.0.0.1");
        upsert("mail.smtp_port", "587");
        upsert("mail.smtp_username", mailAccount.trim());
        upsert("mail.smtp_password", password.trim());
        upsert("mail.smtp_auth", "true");
        upsert("mail.smtp_ssl", "false");
        upsert("mail.smtp_starttls", "true");
        upsert("mail.from_email", prefix + "@" + domain);
        upsert("mail.from_name", "逐浪户外");
        upsert("mail.domain", domain);
        upsert("mail.enabled", "true");
        upsert("mail.dev_mode", "false");
        reload();
        log.info("PMail 本地 SMTP 已配置: {}", mailAccount);
    }

    /** 一键配置 QQ 邮箱 SMTP（发件人 zhulang@ 前缀可自定义） */
    public void setupQqMail(String qqEmail, String authCode, String fromPrefix) {
        if (qqEmail == null || !qqEmail.endsWith("@qq.com")) {
            throw new BusinessException("请使用 QQ 邮箱地址，如 xxx@qq.com");
        }
        if (authCode == null || authCode.isBlank()) {
            throw new BusinessException("请填写 QQ 邮箱 SMTP 授权码（非 QQ 登录密码）");
        }
        String prefix = (fromPrefix == null || fromPrefix.isBlank()) ? "zhulang" : fromPrefix.trim();
        upsert("mail.provider", "QQ_SMTP");
        upsert("mail.smtp_host", "smtp.qq.com");
        upsert("mail.smtp_port", "465");
        upsert("mail.smtp_username", qqEmail.trim());
        upsert("mail.smtp_password", authCode.trim());
        upsert("mail.smtp_auth", "true");
        upsert("mail.smtp_ssl", "true");
        upsert("mail.smtp_starttls", "false");
        upsert("mail.from_email", prefix + "@" + qqEmail.substring(qqEmail.indexOf('@') + 1));
        upsert("mail.from_name", "逐浪户外");
        upsert("mail.enabled", "true");
        upsert("mail.dev_mode", "false");
        reload();
        log.info("QQ 邮箱 SMTP 已配置: {}", qqEmail);
    }

    public MailSettingsVO resolved() {
        MailSettingsVO vo = new MailSettingsVO();
        vo.setProvider(get("mail.provider", "SMTP"));
        vo.setSmtpHost(firstNonBlank(envHost, get("mail.smtp_host", "")));
        vo.setSmtpPort(intVal(firstNonBlank(envPort, get("mail.smtp_port", "465")), 465));
        vo.setSmtpUsername(firstNonBlank(envUsername, get("mail.smtp_username", "")));
        vo.setPasswordConfigured(hasPassword());
        vo.setSmtpAuth(bool("mail.smtp_auth", true));
        vo.setSmtpSsl(bool("mail.smtp_ssl", vo.getSmtpPort() == 465));
        vo.setSmtpStarttls(bool("mail.smtp_starttls", vo.getSmtpPort() != 465));
        vo.setFromEmail(firstNonBlank(envFrom, get("mail.from_email", "")));
        vo.setFromName(get("mail.from_name", "逐浪户外"));
        vo.setDomain(firstNonBlank(envDomain, get("mail.domain", "")));

        boolean forceDev = "true".equalsIgnoreCase(envDevMode)
                || ("true".equalsIgnoreCase(get("mail.dev_mode", "")) && !"false".equalsIgnoreCase(envDevMode));
        boolean smtpReady = !vo.getSmtpHost().isBlank()
                && !vo.getSmtpUsername().isBlank()
                && hasPassword();

        if (forceDev && !"false".equalsIgnoreCase(envDevMode) && envPassword.isBlank()) {
            vo.setDevMode(true);
            vo.setEnabled(false);
            vo.setSendMode("DEV_LOG");
        } else if (smtpReady) {
            vo.setDevMode(false);
            vo.setEnabled(true);
            vo.setSendMode("SMTP");
            if (vo.getFromEmail().isBlank()) {
                vo.setFromEmail(vo.getSmtpUsername());
            }
        } else {
            vo.setDevMode(true);
            vo.setEnabled(false);
            vo.setSendMode("DEV_LOG");
        }
        return vo;
    }

    public MailSettingsVO getSettingsForAdmin() {
        return resolved();
    }

    public void updateSettings(Map<String, String> updates) {
        for (Map.Entry<String, String> e : updates.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) continue;
            String key = e.getKey();
            String val = e.getValue();
            if ("mail.smtp_password".equals(key) && val.isBlank()) continue;
            upsert(key, val);
        }
        if (updates.containsKey("mail.smtp_password") && updates.get("mail.smtp_password") != null
                && !updates.get("mail.smtp_password").isBlank()) {
            upsert("mail.enabled", "true");
            upsert("mail.dev_mode", "false");
        }
        reload();
    }

    public String getPassword() {
        if (envPassword != null && !envPassword.isBlank()) return envPassword;
        return get("mail.smtp_password", "");
    }

    public boolean hasPassword() {
        String pwd = getPassword();
        return pwd != null && !pwd.isBlank();
    }

    public boolean isSmtpReady() {
        return "SMTP".equals(resolved().getSendMode());
    }

    public Map<String, String> exportConfig() {
        Map<String, String> map = new LinkedHashMap<>();
        cache.forEach((k, v) -> {
            if (!"mail.smtp_password".equals(k)) map.put(k, v);
        });
        map.put("mail.password_configured", String.valueOf(hasPassword()));
        return map;
    }

    private void upsert(String key, String value) {
        SysMailConfig existing = configMapper.selectOne(
                new LambdaQueryWrapper<SysMailConfig>().eq(SysMailConfig::getConfigKey, key));
        if (existing != null) {
            existing.setConfigValue(value);
            configMapper.updateById(existing);
        } else {
            SysMailConfig row = new SysMailConfig();
            row.setConfigKey(key);
            row.setConfigValue(value);
            configMapper.insert(row);
        }
        cache.put(key, value);
    }

    private String get(String key, String defaultVal) {
        return cache.getOrDefault(key, defaultVal);
    }

    private boolean bool(String key, boolean defaultVal) {
        String v = get(key, String.valueOf(defaultVal));
        return "true".equalsIgnoreCase(v) || "1".equals(v);
    }

    private int intVal(String v, int defaultVal) {
        try { return Integer.parseInt(v); } catch (Exception e) { return defaultVal; }
    }

    private String firstNonBlank(String... vals) {
        for (String v : vals) {
            if (v != null && !v.isBlank()) return v.trim();
        }
        return "";
    }
}
