package cn.shu.zhulang.modules.minihelper.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.activity.entity.ActivityMember;
import cn.shu.zhulang.modules.activity.mapper.ActivityMemberMapper;
import cn.shu.zhulang.modules.auth.entity.SysUser;
import cn.shu.zhulang.modules.auth.mapper.SysUserMapper;
import cn.shu.zhulang.modules.minihelper.entity.*;
import cn.shu.zhulang.modules.minihelper.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MiniHelperService {
    private final MiniHelperSessionMapper sessionMapper;
    private final MiniHelperTaskMapper taskMapper;
    private final MiniHelperGroupMapper groupMapper;
    private final MiniHelperGroupMemberMapper groupMemberMapper;
    private final MiniHelperPairingBatchMapper pairingBatchMapper;
    private final MiniHelperPairingResultMapper pairingResultMapper;
    private final MiniHelperExportRecordMapper exportRecordMapper;
    private final ActivityMemberMapper activityMemberMapper;
    private final SysUserMapper userMapper;

    public Map<String, Object> dashboard(Long activityId) {
        MiniHelperSession session = sessionMapper.selectOne(new LambdaQueryWrapper<MiniHelperSession>()
                .eq(MiniHelperSession::getActivityId, activityId).eq(MiniHelperSession::getStatus, "active").last("LIMIT 1"));
        Map<String, Object> data = new HashMap<>();
        data.put("session", session);
        if (session != null) {
            long pendingTasks = taskMapper.selectCount(new LambdaQueryWrapper<MiniHelperTask>()
                    .eq(MiniHelperTask::getSessionId, session.getId()).eq(MiniHelperTask::getStatus, "pending"));
            data.put("pendingTasks", pendingTasks);
            data.put("tasks", taskMapper.selectList(new LambdaQueryWrapper<MiniHelperTask>().eq(MiniHelperTask::getSessionId, session.getId())));
        }
        return data;
    }

    public MiniHelperSession createSession(MiniHelperSession session, Long userId) {
        session.setCreatedBy(userId);
        session.setStatus("active");
        sessionMapper.insert(session);
        return session;
    }

    public MiniHelperTask createTask(MiniHelperTask task) {
        if (task.getStatus() == null) task.setStatus("pending");
        taskMapper.insert(task);
        return task;
    }

    public MiniHelperTask updateTask(Long id, MiniHelperTask task) {
        task.setId(id);
        taskMapper.updateById(task);
        return taskMapper.selectById(id);
    }

    public Map<String, Object> generateGroups(Long sessionId, int groupCount, Long userId) {
        MiniHelperSession session = sessionMapper.selectById(sessionId);
        if (session == null) throw new BusinessException("助手会话不存在");
        List<ActivityMember> members = activityMemberMapper.selectList(
                new LambdaQueryWrapper<ActivityMember>().eq(ActivityMember::getActivityId, session.getActivityId()));
        List<Long> userIds = members.stream().map(ActivityMember::getUserId).collect(Collectors.toList());
        Collections.shuffle(userIds);
        MiniHelperGroup group = new MiniHelperGroup();
        group.setSessionId(sessionId);
        group.setGroupCount(groupCount);
        group.setAlgorithm("random");
        group.setCreatedBy(userId);
        group.setCreatedAt(LocalDateTime.now());
        groupMapper.insert(group);
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < userIds.size(); i++) {
            int gn = (i % groupCount) + 1;
            MiniHelperGroupMember gm = new MiniHelperGroupMember();
            gm.setGroupId(group.getId());
            gm.setUserId(userIds.get(i));
            gm.setGroupNumber(gn);
            groupMemberMapper.insert(gm);
            SysUser u = userMapper.selectById(userIds.get(i));
            Map<String, Object> m = new HashMap<>();
            m.put("groupNumber", gn);
            m.put("user", u);
            result.add(m);
        }
        Map<String, Object> resp = new HashMap<>();
        resp.put("group", group);
        resp.put("members", result);
        return resp;
    }

    public Map<String, Object> getGroup(Long groupId) {
        MiniHelperGroup group = groupMapper.selectById(groupId);
        if (group == null) throw new BusinessException("分组不存在");
        List<MiniHelperGroupMember> members = groupMemberMapper.selectList(
                new LambdaQueryWrapper<MiniHelperGroupMember>().eq(MiniHelperGroupMember::getGroupId, groupId));
        Map<String, Object> data = new HashMap<>();
        data.put("group", group);
        data.put("members", members);
        return data;
    }

    public Map<String, Object> generatePairings(Long sessionId, String type, Long userId) {
        MiniHelperSession session = sessionMapper.selectById(sessionId);
        if (session == null) throw new BusinessException("助手会话不存在");
        List<ActivityMember> members = activityMemberMapper.selectList(
                new LambdaQueryWrapper<ActivityMember>().eq(ActivityMember::getActivityId, session.getActivityId()));
        List<Long> userIds = members.stream().map(ActivityMember::getUserId).collect(Collectors.toList());
        Collections.shuffle(userIds);
        MiniHelperPairingBatch batch = new MiniHelperPairingBatch();
        batch.setSessionId(sessionId);
        batch.setPairingType(type != null ? type : "angel");
        batch.setCreatedBy(userId);
        batch.setCreatedAt(LocalDateTime.now());
        pairingBatchMapper.insert(batch);
        List<Map<String, Object>> pairs = new ArrayList<>();
        for (int i = 0; i < userIds.size(); i++) {
            int partnerIdx = (i + userIds.size() / 2) % userIds.size();
            if (partnerIdx == i) partnerIdx = (i + 1) % userIds.size();
            MiniHelperPairingResult pr = new MiniHelperPairingResult();
            pr.setBatchId(batch.getId());
            pr.setUserId(userIds.get(i));
            pr.setPartnerId(userIds.get(partnerIdx));
            pairingResultMapper.insert(pr);
            Map<String, Object> p = new HashMap<>();
            p.put("user", userMapper.selectById(userIds.get(i)));
            p.put("partner", userMapper.selectById(userIds.get(partnerIdx)));
            pairs.add(p);
        }
        Map<String, Object> resp = new HashMap<>();
        resp.put("batch", batch);
        resp.put("pairs", pairs);
        return resp;
    }

    public Map<String, Object> getPairing(Long batchId) {
        MiniHelperPairingBatch batch = pairingBatchMapper.selectById(batchId);
        if (batch == null) throw new BusinessException("匹配批次不存在");
        List<MiniHelperPairingResult> results = pairingResultMapper.selectList(
                new LambdaQueryWrapper<MiniHelperPairingResult>().eq(MiniHelperPairingResult::getBatchId, batchId));
        Map<String, Object> data = new HashMap<>();
        data.put("batch", batch);
        data.put("results", results);
        return data;
    }

    public MiniHelperExportRecord export(Long sessionId, String exportType, Long userId) {
        MiniHelperExportRecord r = new MiniHelperExportRecord();
        r.setSessionId(sessionId);
        r.setExportType(exportType);
        r.setCreatedBy(userId);
        r.setCreatedAt(LocalDateTime.now());
        r.setFilePath("./data/exports/minihelper_" + sessionId + "_" + System.currentTimeMillis() + ".txt");
        exportRecordMapper.insert(r);
        return r;
    }
}
