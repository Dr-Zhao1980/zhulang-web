package cn.shu.zhulang.modules.auth.service;

import cn.shu.zhulang.modules.mail.service.MailSendService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final MailSendService mailSendService;

    public void sendVerificationCode(String to, String code, String purpose) {
        mailSendService.sendVerificationCode(to, code, purpose);
    }
}
