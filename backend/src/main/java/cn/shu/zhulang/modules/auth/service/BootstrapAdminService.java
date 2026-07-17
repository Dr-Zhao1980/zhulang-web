package cn.shu.zhulang.modules.auth.service;

import cn.shu.zhulang.modules.auth.entity.SysUser;
import cn.shu.zhulang.modules.auth.mapper.SysUserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** 首次部署时轮换种子管理员的公开示例密码；密码仅从受限环境文件读取。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BootstrapAdminService implements ApplicationRunner {
    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Value("${zhulang.auth.bootstrap-admin-password:}")
    private String bootstrapPassword;

    @Value("${zhulang.auth.bootstrap-admin-email:}")
    private String bootstrapEmail;

    @Override
    public void run(ApplicationArguments args) {
        if (bootstrapPassword == null || bootstrapPassword.isBlank()) {
            log.warn("未配置 BOOTSTRAP_ADMIN_PASSWORD；种子管理员密码不会自动轮换");
            return;
        }
        if (bootstrapPassword.length() < 12) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD 至少需要12个字符");
        }
        SysUser admin = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, "admin"));
        if (admin == null) return;
        if (!passwordEncoder.matches(bootstrapPassword, admin.getPasswordHash())) {
            admin.setPasswordHash(passwordEncoder.encode(bootstrapPassword));
        }
        if (bootstrapEmail != null && !bootstrapEmail.isBlank()) admin.setEmail(bootstrapEmail.trim().toLowerCase());
        admin.setStatus(1);
        admin.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(admin);
        log.info("种子管理员凭据已从部署环境安全同步");
    }
}
