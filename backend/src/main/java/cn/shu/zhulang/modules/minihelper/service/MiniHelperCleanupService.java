package cn.shu.zhulang.modules.minihelper.service;

import cn.shu.zhulang.config.FileProperties;
import cn.shu.zhulang.modules.minihelper.entity.*;
import cn.shu.zhulang.modules.minihelper.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class MiniHelperCleanupService {
    private final MiniHelperSessionMapper sessionMapper;
    private final MiniHelperTaskMapper taskMapper;
    private final MiniHelperGroupMapper groupMapper;
    private final MiniHelperGroupMemberMapper groupMemberMapper;
    private final MiniHelperPairingBatchMapper pairingBatchMapper;
    private final MiniHelperPairingResultMapper pairingResultMapper;
    private final MiniHelperExportRecordMapper exportRecordMapper;
    private final FileProperties fileProperties;

    @Transactional
    public int invalidatePairings(Long activityId) {
        List<Long> sessionIds = activeSessionIds(activityId);
        if (sessionIds.isEmpty()) return 0;
        List<MiniHelperPairingBatch> batches = pairingBatchMapper.selectList(
                new LambdaQueryWrapper<MiniHelperPairingBatch>()
                        .in(MiniHelperPairingBatch::getSessionId, sessionIds));
        deletePairingBatches(batches);
        return batches.size();
    }

    /**
     * 成员集合或性别变化后，历史分组和天使主人结果都已失去有效性。
     * 返回值保留为被清理的配对批次数，以兼容现有 API 响应。
     */
    @Transactional
    public int invalidateMembershipArtifacts(Long activityId) {
        List<Long> sessionIds = activeSessionIds(activityId);
        if (sessionIds.isEmpty()) return 0;
        deleteGroups(sessionIds);
        List<MiniHelperPairingBatch> batches = pairingBatchMapper.selectList(
                new LambdaQueryWrapper<MiniHelperPairingBatch>()
                        .in(MiniHelperPairingBatch::getSessionId, sessionIds));
        deletePairingBatches(batches);
        return batches.size();
    }

    @Transactional
    public int clearTaskAssignee(Long activityId, Long userId) {
        List<Long> sessionIds = activeSessionIds(activityId);
        if (sessionIds.isEmpty()) return 0;
        return taskMapper.update(null, new LambdaUpdateWrapper<MiniHelperTask>()
                .in(MiniHelperTask::getSessionId, sessionIds)
                .eq(MiniHelperTask::getAssigneeId, userId)
                .set(MiniHelperTask::getAssigneeId, null));
    }

    @Transactional
    public void deleteActivityData(Long activityId) {
        // 绕过 @TableLogic 读取全部历史会话，确保活动删除不会留下孤儿数据或唯一键占位行。
        List<MiniHelperSession> sessions = sessionMapper.selectAllByActivityId(activityId);
        List<Long> sessionIds = sessions.stream().map(MiniHelperSession::getId).toList();
        if (!sessionIds.isEmpty()) {
            deleteGroups(sessionIds);
            deletePairingBatches(pairingBatchMapper.selectList(
                    new LambdaQueryWrapper<MiniHelperPairingBatch>()
                            .in(MiniHelperPairingBatch::getSessionId, sessionIds)));
            sessionIds.forEach(taskMapper::deletePhysicallyBySessionId);
        }

        List<MiniHelperExportRecord> exports = exportRecordMapper.selectList(
                new LambdaQueryWrapper<MiniHelperExportRecord>()
                        .eq(MiniHelperExportRecord::getActivityId, activityId));
        exports.forEach(this::deleteExportFileSafely);
        exportRecordMapper.delete(new LambdaQueryWrapper<MiniHelperExportRecord>()
                .eq(MiniHelperExportRecord::getActivityId, activityId));
        sessionMapper.deletePhysicallyByActivityId(activityId);
    }

    private List<Long> activeSessionIds(Long activityId) {
        return sessionMapper.selectList(new LambdaQueryWrapper<MiniHelperSession>()
                        .eq(MiniHelperSession::getActivityId, activityId))
                .stream().map(MiniHelperSession::getId).toList();
    }

    private void deleteGroups(List<Long> sessionIds) {
        List<MiniHelperGroup> groups = groupMapper.selectList(
                new LambdaQueryWrapper<MiniHelperGroup>().in(MiniHelperGroup::getSessionId, sessionIds));
        List<Long> groupIds = groups.stream().map(MiniHelperGroup::getId).toList();
        if (!groupIds.isEmpty()) {
            groupMemberMapper.delete(new LambdaQueryWrapper<MiniHelperGroupMember>()
                    .in(MiniHelperGroupMember::getGroupId, groupIds));
        }
        groupMapper.delete(new LambdaQueryWrapper<MiniHelperGroup>()
                .in(MiniHelperGroup::getSessionId, sessionIds));
    }

    private void deletePairingBatches(List<MiniHelperPairingBatch> batches) {
        List<Long> batchIds = batches.stream().map(MiniHelperPairingBatch::getId).toList();
        if (batchIds.isEmpty()) return;
        pairingResultMapper.delete(new LambdaQueryWrapper<MiniHelperPairingResult>()
                .in(MiniHelperPairingResult::getBatchId, batchIds));
        pairingBatchMapper.deleteBatchIds(batchIds);
    }

    private void deleteExportFileSafely(MiniHelperExportRecord record) {
        if (record.getFilePath() == null || record.getFilePath().isBlank()) return;
        try {
            Path exportRoot = Paths.get(fileProperties.getExportDir()).toAbsolutePath().normalize();
            Path file = Paths.get(record.getFilePath()).toAbsolutePath().normalize();
            if (file.startsWith(exportRoot)) Files.deleteIfExists(file);
        } catch (Exception exception) {
            log.warn("删除活动导出文件失败: {}", record.getFilePath(), exception);
        }
    }
}
