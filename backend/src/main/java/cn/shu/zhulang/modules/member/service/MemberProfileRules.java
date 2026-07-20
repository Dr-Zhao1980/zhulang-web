package cn.shu.zhulang.modules.member.service;

import cn.shu.zhulang.common.exception.BusinessException;

import java.util.Set;

public final class MemberProfileRules {

    public static final String DEFAULT_GENDER = "未设置";
    public static final String DEFAULT_SIGNATURE = "上大逐浪，不浪会死！";
    private static final Set<String> ALLOWED_GENDERS = Set.of("男", "女", "其他", DEFAULT_GENDER);

    private MemberProfileRules() {
    }

    public static String normalizeNickname(String nickname, String realName) {
        String normalized = trimToNull(nickname);
        return normalized != null ? normalized : requireText(realName, "姓名不能为空");
    }

    public static String normalizeGender(String gender) {
        String normalized = trimToNull(gender);
        if (normalized == null) return DEFAULT_GENDER;
        if (!ALLOWED_GENDERS.contains(normalized)) {
            throw new BusinessException("性别仅支持男、女、其他或未设置");
        }
        return normalized;
    }

    public static String normalizeSignature(String signature) {
        String normalized = trimToNull(signature);
        return normalized != null ? normalized : DEFAULT_SIGNATURE;
    }

    public static String requireText(String value, String message) {
        String normalized = trimToNull(value);
        if (normalized == null) throw new BusinessException(message);
        return normalized;
    }

    public static String trimToNull(String value) {
        if (value == null) return null;
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }
}
