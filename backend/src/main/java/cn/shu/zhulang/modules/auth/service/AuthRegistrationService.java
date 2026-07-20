package cn.shu.zhulang.modules.auth.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.auth.dto.RegisterRequest;
import cn.shu.zhulang.modules.auth.dto.ResetPasswordRequest;
import cn.shu.zhulang.modules.auth.entity.*;
import cn.shu.zhulang.modules.auth.mapper.*;
import cn.shu.zhulang.modules.member.service.MemberProfileRules;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class AuthRegistrationService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Set<String> ALLOWED_ROLES = Set.of("MEMBER", "LEADER", "ADMIN");
    private static final int CODE_EXPIRE_MINUTES = 10;
    private static final int SEND_COOLDOWN_SECONDS = 60;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysEmailCodeMapper emailCodeMapper;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;

    @Value("${zhulang.auth.registration.require-email-code:false}")
    private boolean requireEmailCode;

    @Value("${zhulang.auth.registration.leader-invite-code:}")
    private String leaderInviteCode;

    @Value("${zhulang.auth.registration.admin-invite-code:}")
    private String adminInviteCode;

    public Map<String, Object> registrationPolicy() {
        Map<String, Object> policy = new LinkedHashMap<>();
        policy.put("requireEmailCode", requireEmailCode);
        policy.put("memberRegistrationEnabled", true);
        policy.put("leaderRegistrationEnabled", !leaderInviteCode.isBlank());
        policy.put("adminRegistrationEnabled", !adminInviteCode.isBlank());
        return policy;
    }

    public void sendCode(String email, String purpose) {
        email = normalizeEmail(email);
        validateEmail(email);

        if ("REGISTER".equals(purpose)) {
            SysUser existing = findByEmail(email);
            if (existing != null) throw new BusinessException("该邮箱已注册，请直接登录");
        } else if ("RESET_PASSWORD".equals(purpose)) {
            SysUser existing = findByEmail(email);
            if (existing == null) throw new BusinessException("该邮箱尚未注册");
        } else {
            throw new BusinessException("无效的验证码用途");
        }

        checkSendCooldown(email, purpose);

        String code = generateCode();
        SysEmailCode record = new SysEmailCode();
        record.setEmail(email);
        // 验证码只保存 BCrypt 摘要，数据库泄露时不能直接用于登录或重置密码。
        record.setCode(passwordEncoder.encode(code));
        record.setPurpose(purpose);
        record.setUsed(0);
        record.setExpiresAt(LocalDateTime.now().plusMinutes(CODE_EXPIRE_MINUTES));
        record.setCreatedAt(LocalDateTime.now());
        emailCodeMapper.insert(record);

        try {
            emailService.sendVerificationCode(email, code, purpose);
        } catch (RuntimeException e) {
            emailCodeMapper.deleteById(record.getId());
            throw e instanceof BusinessException be ? be : new BusinessException(e.getMessage());
        }
    }

    @Transactional
    public void register(RegisterRequest req) {
        String email = normalizeEmail(req.getEmail());
        validateEmail(email);
        if (requireEmailCode) {
            if (req.getCode() == null || req.getCode().isBlank()) {
                throw new BusinessException("请输入邮箱验证码");
            }
            verifyCode(email, req.getCode(), "REGISTER");
        }

        if (findByEmail(email) != null) throw new BusinessException("该邮箱已注册");

        String roleType = req.getRoleType() != null ? req.getRoleType().toUpperCase() : "MEMBER";
        if (!ALLOWED_ROLES.contains(roleType)) throw new BusinessException("无效的身份类型");
        validateRoleInvitation(roleType, req.getInvitationCode());

        SysUser user = new SysUser();
        user.setUsername(email);
        user.setEmail(email);
        user.setRealName(req.getRealName().trim());
        user.setNickname(MemberProfileRules.normalizeNickname(req.getNickname(), user.getRealName()));
        user.setGender(MemberProfileRules.normalizeGender(req.getGender()));
        user.setSignature(MemberProfileRules.normalizeSignature(req.getSignature()));
        user.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        user.setStatus(1);
        user.setCreatedAt(LocalDateTime.now());
        userMapper.insert(user);

        SysRole role = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>().eq(SysRole::getCode, roleType));
        if (role == null) throw new BusinessException("系统角色配置异常");

        SysUserRole ur = new SysUserRole();
        ur.setUserId(user.getId());
        ur.setRoleId(role.getId());
        userRoleMapper.insert(ur);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        String email = normalizeEmail(req.getEmail());
        validateEmail(email);
        verifyCode(email, req.getCode(), "RESET_PASSWORD");

        SysUser user = findByEmail(email);
        if (user == null) throw new BusinessException("该邮箱尚未注册");

        user.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    private void verifyCode(String email, String code, String purpose) {
        SysEmailCode record = emailCodeMapper.selectOne(
                new LambdaQueryWrapper<SysEmailCode>()
                        .eq(SysEmailCode::getEmail, email)
                        .eq(SysEmailCode::getPurpose, purpose)
                        .eq(SysEmailCode::getUsed, 0)
                        .gt(SysEmailCode::getExpiresAt, LocalDateTime.now())
                        .orderByDesc(SysEmailCode::getCreatedAt)
                        .last("LIMIT 1"));
        if (record == null || !passwordEncoder.matches(code, record.getCode())) {
            throw new BusinessException("验证码无效或已过期");
        }
        record.setUsed(1);
        emailCodeMapper.updateById(record);
    }

    private void checkSendCooldown(String email, String purpose) {
        List<SysEmailCode> recent = emailCodeMapper.selectList(
                new LambdaQueryWrapper<SysEmailCode>()
                        .eq(SysEmailCode::getEmail, email)
                        .eq(SysEmailCode::getPurpose, purpose)
                        .gt(SysEmailCode::getCreatedAt, LocalDateTime.now().minusSeconds(SEND_COOLDOWN_SECONDS))
                        .orderByDesc(SysEmailCode::getCreatedAt)
                        .last("LIMIT 1"));
        if (!recent.isEmpty()) throw new BusinessException("发送过于频繁，请 " + SEND_COOLDOWN_SECONDS + " 秒后再试");
    }

    private String generateCode() {
        return String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
    }

    private void validateRoleInvitation(String roleType, String invitationCode) {
        if ("MEMBER".equals(roleType)) return;
        String expected = "LEADER".equals(roleType) ? leaderInviteCode : adminInviteCode;
        if (expected == null || expected.isBlank()) {
            throw new BusinessException(("LEADER".equals(roleType) ? "领队" : "管理员") + "注册暂未开放，请联系管理员");
        }
        String supplied = invitationCode == null ? "" : invitationCode.trim();
        // 邀请码本身是高熵随机值；恒定时间字节比较即可。避免每次注册先执行一次
        // 无意义的 BCrypt 编码，降低 WSL 瞬时 CPU 峰值。
        if (!MessageDigest.isEqual(
                supplied.getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8))) {
            throw new BusinessException("身份邀请码不正确");
        }
    }

    private SysUser findByEmail(String email) {
        return userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .and(w -> w.eq(SysUser::getEmail, email).or().eq(SysUser::getUsername, email)));
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    private void validateEmail(String email) {
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new BusinessException("请输入有效的邮箱地址");
        }
    }
}
