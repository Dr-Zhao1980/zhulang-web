package cn.shu.zhulang.modules.activity.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.activity.entity.Activity;
import cn.shu.zhulang.modules.activity.entity.ActivityLeader;
import cn.shu.zhulang.modules.activity.entity.ActivityMember;
import cn.shu.zhulang.modules.activity.mapper.ActivityLeaderMapper;
import cn.shu.zhulang.modules.activity.mapper.ActivityMapper;
import cn.shu.zhulang.modules.activity.mapper.ActivityMemberMapper;
import cn.shu.zhulang.modules.auth.mapper.SysRoleMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ActivityAccessService {
    private final ActivityMapper activityMapper;
    private final ActivityMemberMapper memberMapper;
    private final ActivityLeaderMapper leaderMapper;
    private final SysRoleMapper roleMapper;

    public boolean canManage(Long activityId, Long userId) {
        if (activityId == null || userId == null) return false;
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) return false;
        if (isAdmin(userId)
                || userId.equals(activity.getCreatedBy())
                || userId.equals(activity.getLeaderId())) {
            return true;
        }
        return leaderMapper.selectCount(new LambdaQueryWrapper<ActivityLeader>()
                .eq(ActivityLeader::getActivityId, activityId)
                .eq(ActivityLeader::getUserId, userId)) > 0;
    }

    public boolean canParticipate(Long activityId, Long userId) {
        if (activityId == null || userId == null) return false;
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) return false;
        if (userId.equals(activity.getCreatedBy()) || userId.equals(activity.getLeaderId())
                || leaderMapper.selectCount(new LambdaQueryWrapper<ActivityLeader>()
                .eq(ActivityLeader::getActivityId, activityId)
                .eq(ActivityLeader::getUserId, userId)) > 0) {
            return true;
        }
        return memberMapper.selectCount(new LambdaQueryWrapper<ActivityMember>()
                .eq(ActivityMember::getActivityId, activityId)
                .eq(ActivityMember::getUserId, userId)
                .and(q -> q.isNull(ActivityMember::getStatus)
                        .or().apply("LOWER(status) <> {0}", "cancelled"))) > 0;
    }

    public void requireManager(Long activityId, Long userId) {
        requireExistingActivity(activityId);
        if (!canManage(activityId, userId)) {
            throw new BusinessException(403, "仅该活动领队可以执行此操作");
        }
    }

    public void requireParticipant(Long activityId, Long userId) {
        requireExistingActivity(activityId);
        if (!canParticipate(activityId, userId)) {
            throw new BusinessException(403, "你不属于该活动，无权访问");
        }
    }

    public void requireManage(Long activityId, Long userId) {
        requireManager(activityId, userId);
    }

    public void requireParticipate(Long activityId, Long userId) {
        requireParticipant(activityId, userId);
    }

    public List<Activity> listAccessibleActivities(Long userId) {
        if (userId == null) return List.of();
        if (isAdmin(userId)) {
            return activityMapper.selectList(new LambdaQueryWrapper<Activity>()
                    .orderByDesc(Activity::getCreatedAt).orderByDesc(Activity::getId));
        }
        return activityMapper.selectAccessibleByUserId(userId);
    }

    public List<Activity> listAccessible(Long userId) {
        return listAccessibleActivities(userId);
    }

    private Activity requireExistingActivity(Long activityId) {
        Activity activity = activityId == null ? null : activityMapper.selectById(activityId);
        if (activity == null) throw new BusinessException("活动不存在");
        return activity;
    }

    private boolean isAdmin(Long userId) {
        return roleMapper.selectRolesByUserId(userId).stream()
                .anyMatch(role -> "ADMIN".equals(role.getCode()));
    }
}
