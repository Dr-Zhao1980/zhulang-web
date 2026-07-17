package cn.shu.zhulang.modules.mail.controller;

import cn.shu.zhulang.common.annotation.RequirePermission;
import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.modules.mail.dto.MailSettingsVO;
import cn.shu.zhulang.modules.mail.entity.SysMailLog;
import cn.shu.zhulang.modules.mail.mapper.SysMailLogMapper;
import cn.shu.zhulang.modules.mail.service.MailConfigService;
import cn.shu.zhulang.modules.mail.service.MailSendService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/mail")
@RequiredArgsConstructor
public class MailAdminController {

    private final MailConfigService configService;
    private final MailSendService mailSendService;
    private final SysMailLogMapper mailLogMapper;

    @GetMapping("/settings")
    @RequirePermission("system:admin")
    public Result<MailSettingsVO> settings() {
        return Result.ok(configService.getSettingsForAdmin());
    }

    @PutMapping("/settings")
    @RequirePermission("system:admin")
    public Result<MailSettingsVO> updateSettings(@RequestBody Map<String, String> body) {
        configService.updateSettings(body);
        return Result.ok(configService.getSettingsForAdmin());
    }

    /** 一键配置本地 PMail 自建邮服 */
    @PostMapping("/setup-pmail")
    @RequirePermission("system:admin")
    public Result<MailSettingsVO> setupPmail(@RequestBody Map<String, String> body) {
        configService.setupPmailLocal(body.get("mailAccount"), body.get("password"), body.get("fromPrefix"));
        return Result.ok(configService.getSettingsForAdmin());
    }

    /** 一键配置 QQ 邮箱 SMTP（外部中继，确保用户能收到验证码） */
    @PostMapping("/setup-qq")
    @RequirePermission("system:admin")
    public Result<MailSettingsVO> setupQq(@RequestBody Map<String, String> body) {
        configService.setupQqMail(body.get("qqEmail"), body.get("authCode"), body.get("fromPrefix"));
        return Result.ok(configService.getSettingsForAdmin());
    }

    @PostMapping("/test")
    @RequirePermission("system:admin")
    public Result<Void> test(@RequestBody Map<String, String> body) {
        String to = body.get("to");
        if (to == null || to.isBlank()) {
            return Result.fail("请提供测试收件邮箱");
        }
        mailSendService.sendTest(to.trim());
        return Result.ok();
    }

    @GetMapping("/logs")
    @RequirePermission("system:admin")
    public Result<List<SysMailLog>> logs(@RequestParam(defaultValue = "50") int limit) {
        List<SysMailLog> logs = mailLogMapper.selectList(
                new LambdaQueryWrapper<SysMailLog>()
                        .orderByDesc(SysMailLog::getCreatedAt)
                        .last("LIMIT " + Math.min(limit, 200)));
        return Result.ok(logs);
    }
}
