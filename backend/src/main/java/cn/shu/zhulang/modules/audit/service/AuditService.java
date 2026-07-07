package cn.shu.zhulang.modules.audit.service;

import cn.shu.zhulang.modules.audit.entity.SysAuditLog;
import cn.shu.zhulang.modules.audit.mapper.SysAuditLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditService {
    private final SysAuditLogMapper auditLogMapper;

    public void log(Long userId, String username, String action, String module, String targetType, Long targetId, String detail, String ip) {
        SysAuditLog log = new SysAuditLog();
        log.setUserId(userId);
        log.setUsername(username);
        log.setAction(action);
        log.setModule(module);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetail(detail);
        log.setIp(ip);
        log.setCreatedAt(LocalDateTime.now());
        auditLogMapper.insert(log);
    }

    public List<SysAuditLog> listRecent(int limit) {
        return auditLogMapper.selectList(new LambdaQueryWrapper<SysAuditLog>().orderByDesc(SysAuditLog::getCreatedAt).last("LIMIT " + limit));
    }
}
