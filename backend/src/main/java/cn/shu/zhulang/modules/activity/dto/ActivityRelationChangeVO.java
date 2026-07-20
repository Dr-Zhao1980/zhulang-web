package cn.shu.zhulang.modules.activity.dto;

public record ActivityRelationChangeVO(
        Long activityId,
        Long userId,
        String action,
        int invalidatedPairingBatches
) {
}
