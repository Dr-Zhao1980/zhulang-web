package cn.shu.zhulang.modules.activity.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.activity.entity.Activity;
import cn.shu.zhulang.modules.activity.mapper.ActivityLeaderMapper;
import cn.shu.zhulang.modules.activity.mapper.ActivityMapper;
import cn.shu.zhulang.modules.activity.mapper.ActivityMemberMapper;
import cn.shu.zhulang.modules.auth.entity.SysRole;
import cn.shu.zhulang.modules.auth.mapper.SysRoleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ActivityAccessServiceTest {
    private ActivityMapper activityMapper;
    private ActivityMemberMapper memberMapper;
    private ActivityLeaderMapper leaderMapper;
    private SysRoleMapper roleMapper;
    private ActivityAccessService service;

    @BeforeEach
    void setUp() {
        activityMapper = mock(ActivityMapper.class);
        memberMapper = mock(ActivityMemberMapper.class);
        leaderMapper = mock(ActivityLeaderMapper.class);
        roleMapper = mock(SysRoleMapper.class);
        service = new ActivityAccessService(activityMapper, memberMapper, leaderMapper, roleMapper);
    }

    @Test
    void adminCanManageButDoesNotBecomeParticipantWithoutActivityRelationship() {
        Activity activity = activity(1L, 10L, 10L);
        when(activityMapper.selectById(1L)).thenReturn(activity);
        SysRole admin = new SysRole();
        admin.setCode("ADMIN");
        when(roleMapper.selectRolesByUserId(99L)).thenReturn(List.of(admin));
        when(leaderMapper.selectCount(any())).thenReturn(0L);
        when(memberMapper.selectCount(any())).thenReturn(0L);

        assertTrue(service.canManage(1L, 99L));
        assertFalse(service.canParticipate(1L, 99L));
        assertThrows(BusinessException.class, () -> service.requireParticipant(1L, 99L));
    }

    @Test
    void creatorPrimaryLeaderAndAdditionalLeaderAreParticipants() {
        Activity activity = activity(1L, 10L, 11L);
        when(activityMapper.selectById(1L)).thenReturn(activity);
        when(roleMapper.selectRolesByUserId(any())).thenReturn(List.of());
        when(leaderMapper.selectCount(any())).thenReturn(1L);

        assertTrue(service.canParticipate(1L, 10L));
        assertTrue(service.canParticipate(1L, 11L));
        assertTrue(service.canParticipate(1L, 12L));
    }

    @Test
    void missingActivityIsRejectedBeforePermissionDecision() {
        when(activityMapper.selectById(404L)).thenReturn(null);
        assertFalse(service.canManage(404L, 1L));
        assertFalse(service.canParticipate(404L, 1L));
        assertThrows(BusinessException.class, () -> service.requireManager(404L, 1L));
        assertThrows(BusinessException.class, () -> service.requireParticipant(404L, 1L));
    }

    private Activity activity(Long id, Long creatorId, Long leaderId) {
        Activity activity = new Activity();
        activity.setId(id);
        activity.setCreatedBy(creatorId);
        activity.setLeaderId(leaderId);
        return activity;
    }
}
