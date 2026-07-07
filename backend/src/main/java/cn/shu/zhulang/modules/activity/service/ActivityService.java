package cn.shu.zhulang.modules.activity.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.activity.entity.*;
import cn.shu.zhulang.modules.activity.mapper.*;
import cn.shu.zhulang.modules.auth.entity.SysUser;
import cn.shu.zhulang.modules.auth.mapper.SysUserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ActivityService {
    private final ActivityMapper activityMapper;
    private final ActivityMemberMapper memberMapper;
    private final SysUserMapper userMapper;

    public List<Activity> list(String status) {
        LambdaQueryWrapper<Activity> q = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) q.eq(Activity::getStatus, status);
        return activityMapper.selectList(q.orderByDesc(Activity::getCreatedAt));
    }

    public Activity getById(Long id) {
        Activity a = activityMapper.selectById(id);
        if (a == null) throw new BusinessException("活动不存在");
        return a;
    }

    public Activity create(Activity activity, Long userId) {
        activity.setCreatedBy(userId);
        activity.setLeaderId(userId);
        if (activity.getStatus() == null) activity.setStatus("draft");
        activityMapper.insert(activity);
        return activity;
    }

    public Activity update(Long id, Activity activity) {
        activity.setId(id);
        activityMapper.updateById(activity);
        return getById(id);
    }

    public void delete(Long id) { activityMapper.deleteById(id); }

    public void register(Long activityId, Long userId) {
        Activity a = getById(activityId);
        if (!"published".equals(a.getStatus())) throw new BusinessException("活动未开放报名");
        long count = memberMapper.selectCount(new LambdaQueryWrapper<ActivityMember>().eq(ActivityMember::getActivityId, activityId));
        if (a.getMaxMembers() != null && count >= a.getMaxMembers()) throw new BusinessException("报名人数已满");
        ActivityMember existing = memberMapper.selectOne(new LambdaQueryWrapper<ActivityMember>()
                .eq(ActivityMember::getActivityId, activityId).eq(ActivityMember::getUserId, userId));
        if (existing != null) throw new BusinessException("已报名");
        ActivityMember m = new ActivityMember();
        m.setActivityId(activityId);
        m.setUserId(userId);
        m.setStatus("registered");
        m.setRegisteredAt(LocalDateTime.now());
        memberMapper.insert(m);
    }

    public List<Map<String, Object>> listMembers(Long activityId) {
        List<ActivityMember> members = memberMapper.selectList(
                new LambdaQueryWrapper<ActivityMember>().eq(ActivityMember::getActivityId, activityId));
        return members.stream().map(m -> {
            Map<String, Object> map = new HashMap<>();
            map.put("member", m);
            SysUser u = userMapper.selectById(m.getUserId());
            map.put("user", u);
            return map;
        }).collect(Collectors.toList());
    }
}
