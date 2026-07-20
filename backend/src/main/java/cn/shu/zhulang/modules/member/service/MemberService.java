package cn.shu.zhulang.modules.member.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.auth.entity.SysRole;
import cn.shu.zhulang.modules.auth.entity.SysUser;
import cn.shu.zhulang.modules.auth.entity.SysUserRole;
import cn.shu.zhulang.modules.auth.mapper.SysRoleMapper;
import cn.shu.zhulang.modules.auth.mapper.SysUserMapper;
import cn.shu.zhulang.modules.auth.mapper.SysUserRoleMapper;
import cn.shu.zhulang.modules.member.dto.*;
import cn.shu.zhulang.modules.member.entity.LeaderApplication;
import cn.shu.zhulang.modules.member.mapper.LeaderApplicationMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class MemberService {

    private static final String MEMBER_ROLE = "MEMBER";
    private static final String LEADER_ROLE = "LEADER";
    private static final String ADMIN_ROLE = "ADMIN";
    private static final String PENDING = "PENDING";
    private static final String APPROVED = "APPROVED";
    private static final String REJECTED = "REJECTED";

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final LeaderApplicationMapper leaderApplicationMapper;
    private final PasswordEncoder passwordEncoder;

    public List<MemberSummaryVO> directory(String keyword, String gender) {
        String normalizedKeyword = MemberProfileRules.trimToNull(keyword);
        String normalizedGender = MemberProfileRules.trimToNull(gender);
        LambdaQueryWrapper<SysUser> query = new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getStatus, 1);
        if (normalizedKeyword != null) {
            query.and(q -> q.like(SysUser::getNickname, normalizedKeyword)
                    .or().like(SysUser::getRealName, normalizedKeyword)
                    .or().like(SysUser::getUsername, normalizedKeyword));
        }
        if (normalizedGender != null && !"全部".equals(normalizedGender)) {
            query.eq(SysUser::getGender, MemberProfileRules.normalizeGender(normalizedGender));
        }
        query.orderByAsc(SysUser::getNickname).orderByAsc(SysUser::getId).last("LIMIT 100");
        return userMapper.selectList(query).stream().map(this::toSummary).toList();
    }

    public MemberProfileVO getProfile(Long userId) {
        return toProfile(requireUser(userId));
    }

    @Transactional
    public MemberProfileVO updateProfile(Long userId, UpdateMemberProfileRequest request) {
        SysUser user = requireUser(userId);
        String realName = MemberProfileRules.requireText(request.getRealName(), "姓名不能为空");
        user.setRealName(realName);
        user.setNickname(MemberProfileRules.normalizeNickname(request.getNickname(), realName));
        user.setGender(MemberProfileRules.normalizeGender(request.getGender()));
        user.setSignature(MemberProfileRules.normalizeSignature(request.getSignature()));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        return toProfile(user);
    }

    public LeaderApplicationVO getMyLeaderApplication(Long userId) {
        LeaderApplication application = findApplicationByUserId(userId);
        return application == null ? null : toApplicationVO(application);
    }

    @Transactional
    public LeaderApplicationVO applyForLeader(Long userId, LeaderApplicationRequest request) {
        SysUser user = requireUser(userId);
        List<String> roleCodes = roleMapper.selectRolesByUserId(userId).stream()
                .map(SysRole::getCode)
                .toList();
        if (!roleCodes.contains(MEMBER_ROLE)
                || roleCodes.contains(LEADER_ROLE)
                || roleCodes.contains(ADMIN_ROLE)) {
            throw new BusinessException("当前账号无需申请领队");
        }

        LeaderApplication application = findApplicationByUserId(userId);
        if (application != null && PENDING.equals(application.getStatus())) {
            return toApplicationVO(application);
        }
        LocalDateTime now = LocalDateTime.now();
        if (application == null) {
            application = new LeaderApplication();
            application.setUserId(user.getId());
            application.setCreatedAt(now);
        }
        application.setReason(MemberProfileRules.trimToNull(request == null ? null : request.getReason()));
        application.setStatus(PENDING);
        application.setReviewedBy(null);
        application.setReviewNote(null);
        application.setReviewedAt(null);
        application.setUpdatedAt(now);
        if (application.getId() == null) leaderApplicationMapper.insert(application);
        else leaderApplicationMapper.updateById(application);
        return toApplicationVO(application);
    }

    public List<LeaderApplicationVO> listLeaderApplications(String status) {
        String normalized = MemberProfileRules.trimToNull(status);
        LambdaQueryWrapper<LeaderApplication> query = new LambdaQueryWrapper<>();
        if (normalized != null && !"ALL".equalsIgnoreCase(normalized)) {
            normalized = normalized.toUpperCase(Locale.ROOT);
            if (!List.of(PENDING, APPROVED, REJECTED).contains(normalized)) {
                throw new BusinessException("无效的申请状态");
            }
            query.eq(LeaderApplication::getStatus, normalized);
        }
        query.orderByDesc(LeaderApplication::getCreatedAt);
        return leaderApplicationMapper.selectList(query).stream().map(this::toApplicationVO).toList();
    }

    @Transactional
    public LeaderApplicationVO approveLeaderApplication(Long applicationId, Long reviewerId, String reviewNote) {
        LeaderApplication application = requireApplicationForUpdate(applicationId);
        if (APPROVED.equals(application.getStatus())) {
            grantLeaderRole(application.getUserId());
            return toApplicationVO(application);
        }
        if (!PENDING.equals(application.getStatus())) throw new BusinessException("该申请当前不可批准");
        grantLeaderRole(application.getUserId());
        completeReview(application, APPROVED, reviewerId, reviewNote);
        return toApplicationVO(application);
    }

    @Transactional
    public LeaderApplicationVO rejectLeaderApplication(Long applicationId, Long reviewerId, String reviewNote) {
        LeaderApplication application = requireApplicationForUpdate(applicationId);
        if (REJECTED.equals(application.getStatus())) return toApplicationVO(application);
        if (!PENDING.equals(application.getStatus())) throw new BusinessException("该申请当前不可拒绝");
        completeReview(application, REJECTED, reviewerId, reviewNote);
        return toApplicationVO(application);
    }

    @Transactional
    public void resetPassword(Long userId, String newPassword) {
        SysUser user = requireUser(userId);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    public MemberSummaryVO toSummary(SysUser user) {
        MemberSummaryVO vo = new MemberSummaryVO();
        vo.setId(user.getId());
        vo.setRealName(user.getRealName());
        vo.setNickname(user.getNickname());
        vo.setGender(user.getGender());
        vo.setSignature(user.getSignature());
        vo.setAvatarUrl(user.getAvatarUrl());
        vo.setRoles(roleMapper.selectRolesByUserId(user.getId()).stream().map(SysRole::getCode).toList());
        return vo;
    }

    private MemberProfileVO toProfile(SysUser user) {
        MemberProfileVO vo = new MemberProfileVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setNickname(user.getNickname());
        vo.setGender(user.getGender());
        vo.setSignature(user.getSignature());
        vo.setStudentId(user.getStudentId());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setAvatarUrl(user.getAvatarUrl());
        vo.setRoles(roleMapper.selectRolesByUserId(user.getId()).stream().map(SysRole::getCode).toList());
        return vo;
    }

    private LeaderApplicationVO toApplicationVO(LeaderApplication application) {
        LeaderApplicationVO vo = new LeaderApplicationVO();
        vo.setId(application.getId());
        SysUser applicant = userMapper.selectById(application.getUserId());
        vo.setApplicant(applicant == null ? null : toSummary(applicant));
        vo.setReason(application.getReason());
        vo.setStatus(application.getStatus());
        vo.setReviewedBy(application.getReviewedBy());
        vo.setReviewNote(application.getReviewNote());
        vo.setReviewedAt(application.getReviewedAt());
        vo.setCreatedAt(application.getCreatedAt());
        vo.setUpdatedAt(application.getUpdatedAt());
        return vo;
    }

    private SysUser requireUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException("成员不存在或已停用");
        }
        return user;
    }

    private LeaderApplication findApplicationByUserId(Long userId) {
        return leaderApplicationMapper.selectOne(new LambdaQueryWrapper<LeaderApplication>()
                .eq(LeaderApplication::getUserId, userId).last("LIMIT 1"));
    }

    private LeaderApplication requireApplicationForUpdate(Long id) {
        LeaderApplication application = leaderApplicationMapper.selectByIdForUpdate(id);
        if (application == null) throw new BusinessException("领队申请不存在");
        return application;
    }

    private void grantLeaderRole(Long userId) {
        requireUser(userId);
        SysRole leader = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getCode, LEADER_ROLE).last("LIMIT 1"));
        if (leader == null) throw new BusinessException("系统缺少领队角色配置");
        long existing = userRoleMapper.selectCount(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getUserId, userId).eq(SysUserRole::getRoleId, leader.getId()));
        if (existing == 0) {
            SysUserRole relation = new SysUserRole();
            relation.setUserId(userId);
            relation.setRoleId(leader.getId());
            userRoleMapper.insert(relation);
        }
    }

    private void completeReview(LeaderApplication application, String status, Long reviewerId, String note) {
        LocalDateTime now = LocalDateTime.now();
        application.setStatus(status);
        application.setReviewedBy(reviewerId);
        application.setReviewNote(MemberProfileRules.trimToNull(note));
        application.setReviewedAt(now);
        application.setUpdatedAt(now);
        leaderApplicationMapper.updateById(application);
    }
}
