package cn.shu.zhulang.modules.minihelper.dto;

public record SafeUserVO(
        Long id,
        String realName,
        String nickname,
        String avatarUrl,
        String gender,
        String signature
) {
}
