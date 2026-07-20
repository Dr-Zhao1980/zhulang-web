package cn.shu.zhulang.modules.activity.dto;

public record ActivityMemberVO(
        Long membershipId,
        Long userId,
        String realName,
        String nickname,
        String avatarUrl,
        String gender,
        String signature,
        String status,
        boolean leader
) {
}
