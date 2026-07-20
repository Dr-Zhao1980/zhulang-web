package cn.shu.zhulang.modules.minihelper.dto;

import java.util.List;

public record DashboardVO(
        MiniHelperActivityVO activity,
        SessionVO session,
        long memberCount,
        long pendingTasks,
        boolean canManage,
        List<TaskVO> tasks,
        GroupVO latestGroup,
        PairingBatchVO latestPairing
) {
}
