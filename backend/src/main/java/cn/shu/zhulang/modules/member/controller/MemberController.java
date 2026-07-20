package cn.shu.zhulang.modules.member.controller;

import cn.shu.zhulang.common.result.Result;
import cn.shu.zhulang.common.util.SecurityUtils;
import cn.shu.zhulang.modules.member.dto.*;
import cn.shu.zhulang.modules.member.service.MemberService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
@Validated
public class MemberController {

    private final MemberService memberService;

    @GetMapping("/directory")
    public Result<?> directory(
            @RequestParam(required = false) @Size(max = 64, message = "搜索词不能超过64个字符") String keyword,
            @RequestParam(required = false)
            @Pattern(regexp = "男|女|其他|未设置|全部", message = "无效的性别筛选") String gender) {
        return Result.ok(memberService.directory(keyword, gender));
    }

    @GetMapping("/me/profile")
    public Result<?> myProfile() {
        return Result.ok(memberService.getProfile(SecurityUtils.currentUserId()));
    }

    @PutMapping("/me/profile")
    public Result<?> updateMyProfile(@Valid @RequestBody UpdateMemberProfileRequest request) {
        return Result.ok(memberService.updateProfile(SecurityUtils.currentUserId(), request));
    }

    @GetMapping("/me/leader-application")
    public Result<?> myLeaderApplication() {
        return Result.ok(memberService.getMyLeaderApplication(SecurityUtils.currentUserId()));
    }

    @PostMapping("/me/leader-application")
    @PreAuthorize("hasRole('MEMBER') and !hasRole('LEADER') and !hasRole('ADMIN')")
    public Result<?> applyForLeader(@Valid @RequestBody(required = false) LeaderApplicationRequest request) {
        return Result.ok(memberService.applyForLeader(SecurityUtils.currentUserId(), request));
    }

    @GetMapping("/leader-applications")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<?> leaderApplications(@RequestParam(required = false, defaultValue = "ALL") String status) {
        return Result.ok(memberService.listLeaderApplications(status));
    }

    @GetMapping("/leader-applications/pending")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<?> pendingLeaderApplications() {
        return Result.ok(memberService.listLeaderApplications("PENDING"));
    }

    @PostMapping("/leader-applications/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<?> approveLeaderApplication(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) LeaderApplicationReviewRequest request) {
        String note = request == null ? null : request.getReviewNote();
        return Result.ok(memberService.approveLeaderApplication(id, SecurityUtils.currentUserId(), note));
    }

    @PostMapping("/leader-applications/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<?> rejectLeaderApplication(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) LeaderApplicationReviewRequest request) {
        String note = request == null ? null : request.getReviewNote();
        return Result.ok(memberService.rejectLeaderApplication(id, SecurityUtils.currentUserId(), note));
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<?> resetPassword(@PathVariable Long id, @Valid @RequestBody AdminResetPasswordRequest request) {
        memberService.resetPassword(id, request.getNewPassword());
        return Result.ok();
    }
}
