package cn.shu.zhulang.modules.activity.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.activity.dto.*;
import cn.shu.zhulang.modules.activity.entity.*;
import cn.shu.zhulang.modules.activity.mapper.*;
import cn.shu.zhulang.modules.auth.entity.SysUser;
import cn.shu.zhulang.modules.auth.mapper.SysRoleMapper;
import cn.shu.zhulang.modules.auth.mapper.SysUserMapper;
import cn.shu.zhulang.modules.minihelper.service.MiniHelperCleanupService;
import cn.shu.zhulang.modules.peoplecard.service.PeopleCardCleanupService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ActivityService {
    private final ActivityMapper activityMapper;
    private final ActivityMemberMapper memberMapper;
    private final ActivityLeaderMapper leaderMapper;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final ActivityAccessService accessService;
    private final MiniHelperCleanupService miniHelperCleanupService;
    private final PeopleCardCleanupService peopleCardCleanupService;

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

    @Transactional
    public Activity create(Activity activity, Long userId) {
        validateActivity(activity);
        Long primaryLeaderId = activity.getLeaderId() == null ? userId : activity.getLeaderId();
        requireActiveUser(userId);
        requireActiveUser(primaryLeaderId);
        if (!primaryLeaderId.equals(userId)) requireLeaderOrAdmin(primaryLeaderId);
        LocalDateTime now = LocalDateTime.now();
        activity.setId(null);
        activity.setCreatedBy(userId);
        activity.setLeaderId(primaryLeaderId);
        activity.setStatus(normalizeActivityStatus(activity.getStatus()));
        activity.setCreatedAt(now);
        activity.setUpdatedAt(now);
        activity.setDeleted(0);
        activityMapper.insert(activity);
        addLeaderInternal(activity.getId(), userId, "CREATOR", userId);
        addMemberInternal(activity.getId(), userId, null, userId);
        if (!primaryLeaderId.equals(userId)) {
            addLeaderInternal(activity.getId(), primaryLeaderId, "PRIMARY", userId);
            addMemberInternal(activity.getId(), primaryLeaderId, null, userId);
        }
        return activity;
    }

    @Transactional
    public Activity update(Long id, Activity input, Long userId) {
        accessService.requireManager(id, userId);
        validateActivity(input);
        Activity activity = getById(id);
        activity.setTitle(input.getTitle());
        activity.setDescription(input.getDescription());
        activity.setLocation(input.getLocation());
        activity.setStartTime(input.getStartTime());
        activity.setEndTime(input.getEndTime());
        activity.setMaxMembers(input.getMaxMembers());
        activity.setRouteId(input.getRouteId());
        activity.setStatus(normalizeActivityStatus(input.getStatus()));
        activityMapper.updateById(activity);
        return activity;
    }

    @Transactional
    public void delete(Long id, Long userId) {
        accessService.requireManager(id, userId);
        miniHelperCleanupService.deleteActivityData(id);
        peopleCardCleanupService.cleanupActivity(id);
        memberMapper.delete(new LambdaQueryWrapper<ActivityMember>().eq(ActivityMember::getActivityId, id));
        leaderMapper.delete(new LambdaQueryWrapper<ActivityLeader>().eq(ActivityLeader::getActivityId, id));
        activityMapper.deleteById(id);
    }

    @Transactional
    public void register(Long activityId, Long userId) {
        Activity a = getById(activityId);
        if (!"published".equals(a.getStatus())) throw new BusinessException("活动未开放报名");
        long count = memberMapper.selectCount(new LambdaQueryWrapper<ActivityMember>()
                .eq(ActivityMember::getActivityId, activityId)
                .and(q -> q.isNull(ActivityMember::getStatus)
                        .or().apply("LOWER(status) <> {0}", "cancelled")));
        if (a.getMaxMembers() != null && count >= a.getMaxMembers()) throw new BusinessException("报名人数已满");
        ActivityMember existing = memberMapper.selectOne(new LambdaQueryWrapper<ActivityMember>()
                .eq(ActivityMember::getActivityId, activityId).eq(ActivityMember::getUserId, userId));
        if (existing != null && !isCancelled(existing.getStatus())) throw new BusinessException("已报名");
        if (existing != null) {
            SysUser user = requireActiveUser(userId);
            existing.setStatus("registered");
            existing.setGender(normalizeGender(user.getGender()));
            existing.setAddedBy(userId);
            existing.setRegisteredAt(LocalDateTime.now());
            memberMapper.updateById(existing);
            miniHelperCleanupService.invalidateMembershipArtifacts(activityId);
            return;
        }
        SysUser user = requireActiveUser(userId);
        ActivityMember m = new ActivityMember();
        m.setActivityId(activityId);
        m.setUserId(userId);
        m.setStatus("registered");
        m.setGender(normalizeGender(user.getGender()));
        m.setAddedBy(userId);
        m.setRegisteredAt(LocalDateTime.now());
        memberMapper.insert(m);
        miniHelperCleanupService.invalidateMembershipArtifacts(activityId);
    }

    public List<ActivityMemberVO> listMembers(Long activityId, Long userId) {
        requireReadable(activityId, userId);
        List<ActivityMember> members = memberMapper.selectList(
                new LambdaQueryWrapper<ActivityMember>()
                        .eq(ActivityMember::getActivityId, activityId)
                        .and(q -> q.isNull(ActivityMember::getStatus)
                                .or().apply("LOWER(status) <> {0}", "cancelled"))
                        .orderByAsc(ActivityMember::getId));
        Set<Long> leaderIds = new HashSet<>(leaderMapper.selectList(
                        new LambdaQueryWrapper<ActivityLeader>().eq(ActivityLeader::getActivityId, activityId))
                .stream().map(ActivityLeader::getUserId).toList());
        return members.stream().map(member -> {
            SysUser user = userMapper.selectById(member.getUserId());
            if (user == null) return null;
            String gender = resolvedGender(member, user);
            return new ActivityMemberVO(member.getId(), user.getId(), user.getRealName(), user.getNickname(),
                    user.getAvatarUrl(), gender, user.getSignature(), member.getStatus(), leaderIds.contains(user.getId()));
        }).filter(Objects::nonNull).toList();
    }

    public List<ActivityLeaderVO> listLeaders(Long activityId, Long userId) {
        requireReadable(activityId, userId);
        return leaderMapper.selectList(new LambdaQueryWrapper<ActivityLeader>()
                        .eq(ActivityLeader::getActivityId, activityId)
                        .orderByAsc(ActivityLeader::getId))
                .stream().map(leader -> {
                    SysUser user = userMapper.selectById(leader.getUserId());
                    if (user == null) return null;
                    ActivityMember member = memberMapper.selectOne(new LambdaQueryWrapper<ActivityMember>()
                            .eq(ActivityMember::getActivityId, activityId)
                            .eq(ActivityMember::getUserId, user.getId()).last("LIMIT 1"));
                    return new ActivityLeaderVO(leader.getId(), user.getId(), user.getRealName(), user.getNickname(),
                            user.getAvatarUrl(), resolvedGender(member, user), user.getSignature(),
                            leader.getLeaderRole(), leader.getCreatedAt());
                }).filter(Objects::nonNull).toList();
    }

    @Transactional
    public ActivityRelationChangeVO addMember(Long activityId, AddActivityMemberRequest request, Long operatorId) {
        accessService.requireManager(activityId, operatorId);
        SysUser user = requireActiveUser(request.getUserId());
        ActivityMember existing = memberMapper.selectOne(new LambdaQueryWrapper<ActivityMember>()
                .eq(ActivityMember::getActivityId, activityId)
                .eq(ActivityMember::getUserId, request.getUserId()));
        String gender = normalizeGender(request.getGender() == null
                ? (existing != null && existing.getGender() != null ? existing.getGender() : user.getGender())
                : request.getGender());
        boolean changed = existing == null;
        if (existing == null) {
            addMemberInternal(activityId, request.getUserId(), gender, operatorId);
        } else {
            changed = !Objects.equals(existing.getGender(), gender) || !"registered".equals(existing.getStatus());
            existing.setGender(gender);
            existing.setStatus("registered");
            existing.setAddedBy(operatorId);
            memberMapper.updateById(existing);
        }
        int invalidated = changed ? miniHelperCleanupService.invalidateMembershipArtifacts(activityId) : 0;
        return new ActivityRelationChangeVO(activityId, request.getUserId(),
                existing == null ? "MEMBER_ADDED" : "MEMBER_UPDATED", invalidated);
    }

    @Transactional
    public ActivityRelationChangeVO removeMember(Long activityId, Long memberUserId, Long operatorId) {
        accessService.requireManager(activityId, operatorId);
        Activity activity = getById(activityId);
        if (memberUserId.equals(activity.getCreatedBy()) || memberUserId.equals(activity.getLeaderId())
                || leaderMapper.selectCount(new LambdaQueryWrapper<ActivityLeader>()
                .eq(ActivityLeader::getActivityId, activityId)
                .eq(ActivityLeader::getUserId, memberUserId)) > 0) {
            throw new BusinessException("请先移除该用户的领队身份，创建者和主领队不能移出活动");
        }
        int deleted = memberMapper.delete(new LambdaQueryWrapper<ActivityMember>()
                .eq(ActivityMember::getActivityId, activityId)
                .eq(ActivityMember::getUserId, memberUserId));
        if (deleted == 0) throw new BusinessException("队员不在该活动中");
        int invalidated = miniHelperCleanupService.invalidateMembershipArtifacts(activityId);
        miniHelperCleanupService.clearTaskAssignee(activityId, memberUserId);
        return new ActivityRelationChangeVO(activityId, memberUserId, "MEMBER_REMOVED", invalidated);
    }

    @Transactional
    public ActivityRelationChangeVO addLeader(Long activityId, AddActivityLeaderRequest request, Long operatorId) {
        accessService.requireManager(activityId, operatorId);
        SysUser user = requireActiveUser(request.getUserId());
        requireLeaderOrAdmin(request.getUserId());
        ActivityLeader existing = leaderMapper.selectOne(new LambdaQueryWrapper<ActivityLeader>()
                .eq(ActivityLeader::getActivityId, activityId)
                .eq(ActivityLeader::getUserId, request.getUserId()));
        if (existing == null) addLeaderInternal(activityId, request.getUserId(), "CO_LEADER", operatorId);
        ActivityMember member = memberMapper.selectOne(new LambdaQueryWrapper<ActivityMember>()
                .eq(ActivityMember::getActivityId, activityId)
                .eq(ActivityMember::getUserId, request.getUserId()));
        int invalidated = 0;
        if (member == null) {
            addMemberInternal(activityId, request.getUserId(), request.getGender(), operatorId);
            invalidated = miniHelperCleanupService.invalidateMembershipArtifacts(activityId);
        } else {
            String gender = normalizeGender(request.getGender() == null
                    ? (member.getGender() == null ? user.getGender() : member.getGender())
                    : request.getGender());
            boolean wasCancelled = isCancelled(member.getStatus());
            boolean membershipChanged = wasCancelled
                    || !Objects.equals(gender, member.getGender());
            if (membershipChanged) {
                member.setStatus("registered");
                member.setGender(gender);
                member.setAddedBy(operatorId);
                if (wasCancelled) member.setRegisteredAt(LocalDateTime.now());
                memberMapper.updateById(member);
                invalidated = miniHelperCleanupService.invalidateMembershipArtifacts(activityId);
            }
        }
        return new ActivityRelationChangeVO(activityId, request.getUserId(),
                existing == null ? "LEADER_ADDED" : "LEADER_UNCHANGED", invalidated);
    }

    @Transactional
    public ActivityRelationChangeVO removeLeader(Long activityId, Long leaderUserId, Long operatorId) {
        accessService.requireManager(activityId, operatorId);
        Activity activity = getById(activityId);
        if (leaderUserId.equals(activity.getCreatedBy()) || leaderUserId.equals(activity.getLeaderId())) {
            throw new BusinessException("活动创建者和主领队不能被移除");
        }
        int deleted = leaderMapper.delete(new LambdaQueryWrapper<ActivityLeader>()
                .eq(ActivityLeader::getActivityId, activityId)
                .eq(ActivityLeader::getUserId, leaderUserId));
        if (deleted == 0) throw new BusinessException("该用户不是活动领队");
        return new ActivityRelationChangeVO(activityId, leaderUserId, "LEADER_REMOVED", 0);
    }

    public List<Activity> listAccessible(Long userId) {
        return accessService.listAccessibleActivities(userId);
    }

    private void addLeaderInternal(Long activityId, Long userId, String role, Long operatorId) {
        ActivityLeader leader = new ActivityLeader();
        leader.setActivityId(activityId);
        leader.setUserId(userId);
        leader.setLeaderRole(role);
        leader.setCreatedBy(operatorId);
        leader.setCreatedAt(LocalDateTime.now());
        leaderMapper.insert(leader);
    }

    private void addMemberInternal(Long activityId, Long userId, String gender, Long operatorId) {
        SysUser user = requireActiveUser(userId);
        ActivityMember member = new ActivityMember();
        member.setActivityId(activityId);
        member.setUserId(userId);
        member.setStatus("registered");
        member.setGender(normalizeGender(gender == null ? user.getGender() : gender));
        member.setAddedBy(operatorId);
        member.setRegisteredAt(LocalDateTime.now());
        memberMapper.insert(member);
    }

    private SysUser requireActiveUser(Long userId) {
        SysUser user = userId == null ? null : userMapper.selectById(userId);
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException("用户不存在或已停用");
        }
        return user;
    }

    private void requireLeaderOrAdmin(Long userId) {
        boolean permitted = roleMapper.selectRolesByUserId(userId).stream()
                .anyMatch(role -> "LEADER".equalsIgnoreCase(role.getCode())
                        || "ADMIN".equalsIgnoreCase(role.getCode()));
        if (!permitted) throw new BusinessException("只能将领队或管理员添加为活动领队");
    }

    private boolean isCancelled(String status) {
        return status != null && "cancelled".equalsIgnoreCase(status.trim());
    }

    private String resolvedGender(ActivityMember member, SysUser user) {
        String membershipGender = member == null ? "UNKNOWN" : normalizeGender(member.getGender());
        return "UNKNOWN".equals(membershipGender) ? normalizeGender(user.getGender()) : membershipGender;
    }

    private void validateActivity(Activity activity) {
        if (activity == null || activity.getTitle() == null || activity.getTitle().isBlank()) {
            throw new BusinessException("活动名称不能为空");
        }
        String title = activity.getTitle().trim();
        if (title.length() > 255) throw new BusinessException("活动名称不能超过255个字符");
        activity.setTitle(title);
        if (activity.getLocation() != null) {
            String location = activity.getLocation().trim();
            if (location.length() > 255) throw new BusinessException("活动地点不能超过255个字符");
            activity.setLocation(location.isEmpty() ? null : location);
        }
        if (activity.getMaxMembers() != null && (activity.getMaxMembers() < 1 || activity.getMaxMembers() > 10000)) {
            throw new BusinessException("活动人数上限须在1到10000之间");
        }
        if (activity.getStartTime() != null && activity.getEndTime() != null
                && activity.getEndTime().isBefore(activity.getStartTime())) {
            throw new BusinessException("活动结束时间不能早于开始时间");
        }
    }

    public static String normalizeGender(String gender) {
        if (gender == null || gender.isBlank()) return "UNKNOWN";
        return switch (gender.trim().toUpperCase(Locale.ROOT)) {
            case "男", "MALE", "M", "BOY" -> "MALE";
            case "女", "FEMALE", "F", "GIRL" -> "FEMALE";
            default -> "UNKNOWN";
        };
    }

    private String normalizeActivityStatus(String status) {
        String normalized = status == null || status.isBlank() ? "draft" : status.trim().toLowerCase(Locale.ROOT);
        if (!Set.of("draft", "published", "archived", "closed").contains(normalized)) {
            throw new BusinessException("活动状态不合法");
        }
        return normalized;
    }

    private void requireReadable(Long activityId, Long userId) {
        if (!accessService.canManage(activityId, userId) && !accessService.canParticipate(activityId, userId)) {
            accessService.requireParticipant(activityId, userId);
        }
    }
}
