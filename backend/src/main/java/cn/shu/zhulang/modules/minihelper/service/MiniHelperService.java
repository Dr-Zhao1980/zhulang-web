package cn.shu.zhulang.modules.minihelper.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.config.FileProperties;
import cn.shu.zhulang.modules.activity.entity.Activity;
import cn.shu.zhulang.modules.activity.entity.ActivityMember;
import cn.shu.zhulang.modules.activity.mapper.ActivityMapper;
import cn.shu.zhulang.modules.activity.mapper.ActivityMemberMapper;
import cn.shu.zhulang.modules.activity.service.ActivityAccessService;
import cn.shu.zhulang.modules.activity.service.ActivityService;
import cn.shu.zhulang.modules.auth.entity.SysUser;
import cn.shu.zhulang.modules.auth.mapper.SysUserMapper;
import cn.shu.zhulang.modules.minihelper.dto.*;
import cn.shu.zhulang.modules.minihelper.entity.*;
import cn.shu.zhulang.modules.minihelper.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class MiniHelperService {
    private static final Set<String> TASK_STATUSES = Set.of("PENDING", "IN_PROGRESS", "DONE");
    private static final long MAX_CONVERT_FILE_SIZE = 20L * 1024 * 1024;
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");

    private final MiniHelperSessionMapper sessionMapper;
    private final MiniHelperTaskMapper taskMapper;
    private final MiniHelperGroupMapper groupMapper;
    private final MiniHelperGroupMemberMapper groupMemberMapper;
    private final MiniHelperPairingBatchMapper pairingBatchMapper;
    private final MiniHelperPairingResultMapper pairingResultMapper;
    private final MiniHelperExportRecordMapper exportRecordMapper;
    private final ActivityMapper activityMapper;
    private final ActivityMemberMapper activityMemberMapper;
    private final SysUserMapper userMapper;
    private final ActivityAccessService activityAccessService;
    private final MiniHelperAssignmentService assignmentService;
    private final FileProperties fileProperties;

    public List<MiniHelperActivityVO> listActivities(Long userId) {
        return activityAccessService.listAccessibleActivities(userId).stream()
                .map(activity -> toActivityVO(activity, userId)).toList();
    }

    public DashboardVO dashboard(Long activityId, Long userId) {
        requireReadable(activityId, userId);
        Activity activity = requireActivity(activityId);
        MiniHelperSession session = findSessionByActivity(activityId);
        List<TaskVO> tasks = session == null ? List.of() : taskMapper.selectList(
                        new LambdaQueryWrapper<MiniHelperTask>()
                                .eq(MiniHelperTask::getSessionId, session.getId())
                                .orderByAsc(MiniHelperTask::getDueTime)
                                .orderByDesc(MiniHelperTask::getCreatedAt))
                .stream().map(task -> toTaskVO(task, activityId)).toList();
        long pending = tasks.stream().filter(task -> "PENDING".equals(task.status())).count();
        long memberCount = activeMembers(activityId).size();
        MiniHelperGroup latestGroup = session == null ? null : groupMapper.selectOne(
                new LambdaQueryWrapper<MiniHelperGroup>()
                        .eq(MiniHelperGroup::getSessionId, session.getId())
                        .orderByDesc(MiniHelperGroup::getId).last("LIMIT 1"));
        MiniHelperPairingBatch latestPairing = session == null ? null : pairingBatchMapper.selectOne(
                new LambdaQueryWrapper<MiniHelperPairingBatch>()
                        .eq(MiniHelperPairingBatch::getSessionId, session.getId()).last("LIMIT 1"));
        boolean manager = activityAccessService.canManage(activityId, userId);
        return new DashboardVO(toActivityVO(activity, userId), toSessionVO(session), memberCount, pending,
                manager, tasks, latestGroup == null ? null : toGroupVO(latestGroup),
                latestPairing == null ? null : toPairingBatchVO(latestPairing, activityId,
                        manager ? null : userId, manager));
    }

    @Transactional
    public SessionVO createSession(CreateSessionRequest request, Long userId) {
        activityAccessService.requireManager(request.getActivityId(), userId);
        MiniHelperSession existing = findSessionByActivity(request.getActivityId());
        if (existing != null) {
            if (request.getName() != null && !request.getName().isBlank()) existing.setName(request.getName().trim());
            if (request.getConfigJson() != null) existing.setConfigJson(request.getConfigJson());
            existing.setStatus("ACTIVE");
            sessionMapper.updateById(existing);
            return toSessionVO(sessionMapper.selectById(existing.getId()));
        }
        Activity activity = requireActivity(request.getActivityId());
        MiniHelperSession session = new MiniHelperSession();
        session.setActivityId(activity.getId());
        session.setName(request.getName() == null || request.getName().isBlank()
                ? activity.getTitle() + "助手" : request.getName().trim());
        session.setConfigJson(request.getConfigJson());
        session.setStatus("ACTIVE");
        session.setCreatedBy(userId);
        session.setCreatedAt(LocalDateTime.now());
        session.setUpdatedAt(LocalDateTime.now());
        session.setDeleted(0);
        sessionMapper.insert(session);
        return toSessionVO(session);
    }

    public List<TaskVO> listTasks(Long activityId, Long userId) {
        requireReadable(activityId, userId);
        MiniHelperSession session = findSessionByActivity(activityId);
        if (session == null) return List.of();
        return taskMapper.selectList(new LambdaQueryWrapper<MiniHelperTask>()
                        .eq(MiniHelperTask::getSessionId, session.getId())
                        .orderByAsc(MiniHelperTask::getDueTime)
                        .orderByDesc(MiniHelperTask::getCreatedAt))
                .stream().map(task -> toTaskVO(task, activityId)).toList();
    }

    public TaskVO getTask(Long taskId, Long userId) {
        MiniHelperTask task = requireTask(taskId);
        MiniHelperSession session = requireSession(task.getSessionId());
        requireReadable(session.getActivityId(), userId);
        return toTaskVO(task, session.getActivityId());
    }

    @Transactional
    public TaskVO createTask(CreateTaskRequest request, Long userId) {
        MiniHelperSession session = requireSession(request.getSessionId());
        activityAccessService.requireManager(session.getActivityId(), userId);
        validateAssignee(session.getActivityId(), request.getAssigneeId());
        MiniHelperTask task = new MiniHelperTask();
        task.setSessionId(session.getId());
        task.setTitle(request.getTitle().trim());
        task.setDescription(trimToNull(request.getDescription()));
        task.setAssigneeId(request.getAssigneeId());
        task.setStatus(normalizeTaskStatus(request.getStatus()));
        task.setDueTime(request.getDueTime());
        task.setCreatedAt(LocalDateTime.now());
        task.setUpdatedAt(LocalDateTime.now());
        task.setDeleted(0);
        taskMapper.insert(task);
        return toTaskVO(task, session.getActivityId());
    }

    @Transactional
    public TaskVO updateTask(Long taskId, UpdateTaskRequest request, Long userId) {
        MiniHelperTask task = requireTask(taskId);
        MiniHelperSession session = requireSession(task.getSessionId());
        activityAccessService.requireManager(session.getActivityId(), userId);
        if (request.getTitle() != null) {
            if (request.getTitle().isBlank()) throw new BusinessException("任务标题不能为空");
            task.setTitle(request.getTitle().trim());
        }
        if (request.getDescription() != null) task.setDescription(trimToNull(request.getDescription()));
        if (Boolean.TRUE.equals(request.getClearAssignee())) task.setAssigneeId(null);
        else if (request.getAssigneeId() != null) {
            validateAssignee(session.getActivityId(), request.getAssigneeId());
            task.setAssigneeId(request.getAssigneeId());
        }
        if (request.getStatus() != null) task.setStatus(normalizeTaskStatus(request.getStatus()));
        if (Boolean.TRUE.equals(request.getClearDueTime())) task.setDueTime(null);
        else if (request.getDueTime() != null) task.setDueTime(request.getDueTime());
        task.setUpdatedAt(LocalDateTime.now());
        taskMapper.updateById(task);
        return toTaskVO(taskMapper.selectById(taskId), session.getActivityId());
    }

    @Transactional
    public void deleteTask(Long taskId, Long userId) {
        MiniHelperTask task = requireTask(taskId);
        MiniHelperSession session = requireSession(task.getSessionId());
        activityAccessService.requireManager(session.getActivityId(), userId);
        taskMapper.deleteById(taskId);
    }

    @Transactional
    public GroupVO generateGroups(GenerateGroupsRequest request, Long userId) {
        MiniHelperSession session = requireSession(request.getSessionId());
        activityAccessService.requireManager(session.getActivityId(), userId);
        List<ActivityMember> members = activeMembers(session.getActivityId());
        List<MiniHelperAssignmentService.GroupAssignment> assignments = assignmentService.balancedGroups(
                members.stream().map(ActivityMember::getUserId).toList(), request.getGroupCount());
        MiniHelperGroup group = new MiniHelperGroup();
        group.setSessionId(session.getId());
        group.setGroupCount(request.getGroupCount());
        group.setAlgorithm("BALANCED_RANDOM");
        group.setCreatedBy(userId);
        group.setCreatedAt(LocalDateTime.now());
        groupMapper.insert(group);
        for (MiniHelperAssignmentService.GroupAssignment assignment : assignments) {
            MiniHelperGroupMember member = new MiniHelperGroupMember();
            member.setGroupId(group.getId());
            member.setUserId(assignment.userId());
            member.setGroupNumber(assignment.groupNumber());
            groupMemberMapper.insert(member);
        }
        return toGroupVO(group);
    }

    public GroupVO getGroup(Long groupId, Long userId) {
        MiniHelperGroup group = groupMapper.selectById(groupId);
        if (group == null) throw new BusinessException("分组不存在");
        MiniHelperSession session = requireSession(group.getSessionId());
        requireReadable(session.getActivityId(), userId);
        return toGroupVO(group);
    }

    @Transactional
    public PairingBatchVO generatePairings(GeneratePairingsRequest request, Long userId) {
        MiniHelperSession session = requireSession(request.getSessionId());
        activityAccessService.requireManager(session.getActivityId(), userId);
        if (pairingBatchMapper.selectCount(new LambdaQueryWrapper<MiniHelperPairingBatch>()
                .eq(MiniHelperPairingBatch::getSessionId, session.getId())) > 0) {
            throw new BusinessException("该活动已有天使主人匹配，请先删除后重新生成");
        }
        MiniHelperAssignmentService.PairingMode mode = normalizePairingMode(request.getMode());
        List<ActivityMember> members = activeMembers(session.getActivityId());
        List<MiniHelperAssignmentService.Candidate> candidates = members.stream()
                .map(member -> new MiniHelperAssignmentService.Candidate(member.getUserId(),
                        resolvedGender(member, userMapper.selectById(member.getUserId())))).toList();
        Map<Long, Long> mapping = assignmentService.pair(candidates, mode);
        MiniHelperPairingBatch batch = new MiniHelperPairingBatch();
        batch.setSessionId(session.getId());
        batch.setPairingType(mode.name());
        batch.setCreatedBy(userId);
        batch.setCreatedAt(LocalDateTime.now());
        pairingBatchMapper.insert(batch);
        mapping.forEach((memberId, masterId) -> {
            MiniHelperPairingResult result = new MiniHelperPairingResult();
            result.setBatchId(batch.getId());
            result.setUserId(memberId);
            result.setPartnerId(masterId);
            pairingResultMapper.insert(result);
        });
        return toPairingBatchVO(batch, session.getActivityId(), null, true);
    }

    public PairingBatchVO getPairing(Long batchId, Long userId) {
        MiniHelperPairingBatch batch = requirePairingBatch(batchId);
        MiniHelperSession session = requireSession(batch.getSessionId());
        boolean manager = activityAccessService.canManage(session.getActivityId(), userId);
        if (!manager) activityAccessService.requireParticipant(session.getActivityId(), userId);
        return toPairingBatchVO(batch, session.getActivityId(), manager ? null : userId, manager);
    }

    public MyPairingVO myPairing(Long activityId, Long userId) {
        if (!activityAccessService.canParticipate(activityId, userId)) {
            if (activityAccessService.canManage(activityId, userId)) return null;
            activityAccessService.requireParticipant(activityId, userId);
        }
        MiniHelperSession session = findSessionByActivity(activityId);
        if (session == null) return null;
        MiniHelperPairingBatch batch = pairingBatchMapper.selectOne(new LambdaQueryWrapper<MiniHelperPairingBatch>()
                .eq(MiniHelperPairingBatch::getSessionId, session.getId()).last("LIMIT 1"));
        if (batch == null) return null;
        MiniHelperPairingResult result = pairingResultMapper.selectOne(
                new LambdaQueryWrapper<MiniHelperPairingResult>()
                        .eq(MiniHelperPairingResult::getBatchId, batch.getId())
                        .eq(MiniHelperPairingResult::getUserId, userId).last("LIMIT 1"));
        if (result == null) return null;
        return new MyPairingVO(batch.getId(), activityId, batch.getPairingType(), batch.getCreatedAt(),
                safeUser(result.getPartnerId(), activityId));
    }

    @Transactional
    public void deletePairing(Long batchId, Long userId) {
        MiniHelperPairingBatch batch = requirePairingBatch(batchId);
        MiniHelperSession session = requireSession(batch.getSessionId());
        activityAccessService.requireManager(session.getActivityId(), userId);
        pairingResultMapper.delete(new LambdaQueryWrapper<MiniHelperPairingResult>()
                .eq(MiniHelperPairingResult::getBatchId, batchId));
        pairingBatchMapper.deleteById(batchId);
    }

    @Transactional(rollbackFor = Exception.class)
    public ExportRecordVO export(ExportRequest request, Long userId) throws Exception {
        MiniHelperSession session = requireSession(request.getSessionId());
        activityAccessService.requireManager(session.getActivityId(), userId);
        String exportType = request.getExportType() == null ? "XLSX"
                : request.getExportType().trim().toUpperCase(Locale.ROOT);
        if (!"XLSX".equals(exportType)) throw new BusinessException("助手导出仅支持 XLSX 格式");
        Path exportDir = exportDirectory();
        String fileName = "minihelper_activity_" + session.getActivityId() + "_"
                + FILE_TIME.format(LocalDateTime.now()) + ".xlsx";
        Path file = exportDir.resolve(fileName).normalize();
        if (!file.startsWith(exportDir)) throw new BusinessException("非法导出路径");
        try {
            writeWorkbook(file, session);
            MiniHelperExportRecord record = saveExportRecord(session.getActivityId(), session.getId(),
                    "XLSX", file, fileName,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", userId);
            return toExportVO(record);
        } catch (Exception exception) {
            Files.deleteIfExists(file);
            throw exception;
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public ExportRecordVO convertDocument(MultipartFile file, Long userId) throws Exception {
        if (file == null || file.isEmpty()) throw new BusinessException("请选择 Excel 文件");
        if (file.getSize() > MAX_CONVERT_FILE_SIZE) throw new BusinessException("Excel 文件不能超过20MB");
        String originalName = file.getOriginalFilename() == null ? "workbook.xlsx" : file.getOriginalFilename();
        String lowerName = originalName.toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".xls") && !lowerName.endsWith(".xlsx")) {
            throw new BusinessException("仅支持 .xls 或 .xlsx 文件");
        }
        String baseName = sanitizeBaseName(originalName);
        Path exportDir = exportDirectory();
        String fileName = baseName + "_converted_" + FILE_TIME.format(LocalDateTime.now()) + ".docx";
        Path output = exportDir.resolve(fileName).normalize();
        if (!output.startsWith(exportDir)) throw new BusinessException("非法导出路径");
        try (InputStream input = file.getInputStream();
             Workbook workbook = WorkbookFactory.create(input);
             XWPFDocument document = new XWPFDocument();
             OutputStream stream = Files.newOutputStream(output)) {
            if (workbook.getNumberOfSheets() == 0) throw new BusinessException("Excel 文件没有工作表");
            writeWorkbookAsDocument(workbook, document);
            document.write(stream);
        } catch (Exception exception) {
            Files.deleteIfExists(output);
            throw exception;
        }
        try {
            MiniHelperExportRecord record = saveExportRecord(null, null,
                    "DOCX", output, fileName,
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document", userId);
            return toExportVO(record);
        } catch (Exception exception) {
            Files.deleteIfExists(output);
            throw exception;
        }
    }

    public DownloadResource resolveExport(Long exportId, Long userId) {
        MiniHelperExportRecord record = exportRecordMapper.selectById(exportId);
        if (record == null) throw new BusinessException("导出文件不存在");
        Long activityId = record.getActivityId();
        if (activityId == null && record.getSessionId() != null) {
            activityId = requireSession(record.getSessionId()).getActivityId();
        }
        if (activityId == null) {
            if (!Objects.equals(record.getCreatedBy(), userId)) {
                throw new BusinessException(403, "无权下载他人生成的文件");
            }
        } else {
            activityAccessService.requireManager(activityId, userId);
        }
        Path exportDir = exportDirectory();
        Path file = Paths.get(record.getFilePath()).toAbsolutePath().normalize();
        if (!file.startsWith(exportDir) || !Files.isRegularFile(file)) {
            throw new BusinessException("导出文件已失效，请重新生成");
        }
        String contentType = record.getContentType() == null ? "application/octet-stream" : record.getContentType();
        return new DownloadResource(file, record.getFileName(), contentType);
    }

    public record DownloadResource(Path path, String fileName, String contentType) {
    }

    private MiniHelperActivityVO toActivityVO(Activity activity, Long userId) {
        return new MiniHelperActivityVO(activity.getId(), activity.getTitle(), activity.getDescription(),
                activity.getLocation(), activity.getStartTime(), activity.getEndTime(), activity.getStatus(),
                activeMembers(activity.getId()).size(), activityAccessService.canManage(activity.getId(), userId),
                activityAccessService.canParticipate(activity.getId(), userId));
    }

    private SessionVO toSessionVO(MiniHelperSession session) {
        if (session == null) return null;
        return new SessionVO(session.getId(), session.getActivityId(), session.getName(), session.getConfigJson(),
                session.getStatus(), session.getCreatedAt(), session.getUpdatedAt());
    }

    private TaskVO toTaskVO(MiniHelperTask task, Long activityId) {
        return new TaskVO(task.getId(), task.getSessionId(), task.getTitle(), task.getDescription(),
                task.getAssigneeId() == null ? null : safeUser(task.getAssigneeId(), activityId),
                normalizeTaskStatus(task.getStatus()), task.getDueTime(), task.getCreatedAt(), task.getUpdatedAt());
    }

    private GroupVO toGroupVO(MiniHelperGroup group) {
        MiniHelperSession session = requireSession(group.getSessionId());
        List<GroupMemberVO> members = groupMemberMapper.selectList(
                        new LambdaQueryWrapper<MiniHelperGroupMember>()
                                .eq(MiniHelperGroupMember::getGroupId, group.getId())
                                .orderByAsc(MiniHelperGroupMember::getGroupNumber)
                                .orderByAsc(MiniHelperGroupMember::getId))
                .stream().map(member -> new GroupMemberVO(member.getGroupNumber(),
                        safeUser(member.getUserId(), session.getActivityId()))).toList();
        return new GroupVO(group.getId(), group.getSessionId(), group.getGroupCount(), group.getAlgorithm(),
                group.getCreatedAt(), members);
    }

    private PairingBatchVO toPairingBatchVO(MiniHelperPairingBatch batch, Long activityId,
                                            Long onlyMemberId, boolean fullView) {
        LambdaQueryWrapper<MiniHelperPairingResult> query = new LambdaQueryWrapper<MiniHelperPairingResult>()
                .eq(MiniHelperPairingResult::getBatchId, batch.getId())
                .orderByAsc(MiniHelperPairingResult::getId);
        if (onlyMemberId != null) query.eq(MiniHelperPairingResult::getUserId, onlyMemberId);
        List<PairingVO> pairings = pairingResultMapper.selectList(query).stream()
                .map(result -> new PairingVO(result.getId(), safeUser(result.getUserId(), activityId),
                        safeUser(result.getPartnerId(), activityId))).toList();
        return new PairingBatchVO(batch.getId(), batch.getSessionId(), activityId, batch.getPairingType(),
                batch.getCreatedAt(), fullView, pairings);
    }

    private ExportRecordVO toExportVO(MiniHelperExportRecord record) {
        return new ExportRecordVO(record.getId(), record.getActivityId(), record.getSessionId(),
                record.getExportType(), record.getFileName(), record.getFileSize(), record.getCreatedAt(),
                "/api/mini-helper/exports/" + record.getId() + "/download");
    }

    private SafeUserVO safeUser(Long userId, Long activityId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) throw new BusinessException("活动成员不存在");
        ActivityMember member = activityMemberMapper.selectOne(new LambdaQueryWrapper<ActivityMember>()
                .eq(ActivityMember::getActivityId, activityId)
                .eq(ActivityMember::getUserId, userId).last("LIMIT 1"));
        return new SafeUserVO(user.getId(), user.getRealName(), user.getNickname(), user.getAvatarUrl(),
                resolvedGender(member, user), user.getSignature());
    }

    private String resolvedGender(ActivityMember member, SysUser user) {
        if (user == null) throw new BusinessException("活动成员不存在或已失效");
        String membershipGender = member == null ? "UNKNOWN" : ActivityService.normalizeGender(member.getGender());
        return "UNKNOWN".equals(membershipGender) ? ActivityService.normalizeGender(user.getGender()) : membershipGender;
    }

    private List<ActivityMember> activeMembers(Long activityId) {
        return activityMemberMapper.selectList(new LambdaQueryWrapper<ActivityMember>()
                .eq(ActivityMember::getActivityId, activityId)
                .and(q -> q.isNull(ActivityMember::getStatus)
                        .or().apply("LOWER(status) <> {0}", "cancelled"))
                .orderByAsc(ActivityMember::getId));
    }

    private void validateAssignee(Long activityId, Long assigneeId) {
        if (assigneeId == null) return;
        if (activeMembers(activityId).stream().noneMatch(member -> assigneeId.equals(member.getUserId()))) {
            throw new BusinessException("任务负责人必须是该活动成员");
        }
    }

    private Activity requireActivity(Long activityId) {
        Activity activity = activityId == null ? null : activityMapper.selectById(activityId);
        if (activity == null) throw new BusinessException("活动不存在");
        return activity;
    }

    private MiniHelperSession findSessionByActivity(Long activityId) {
        return sessionMapper.selectOne(new LambdaQueryWrapper<MiniHelperSession>()
                .eq(MiniHelperSession::getActivityId, activityId).last("LIMIT 1"));
    }

    private MiniHelperSession requireSession(Long sessionId) {
        MiniHelperSession session = sessionId == null ? null : sessionMapper.selectById(sessionId);
        if (session == null) throw new BusinessException("助手会话不存在");
        return session;
    }

    private MiniHelperTask requireTask(Long taskId) {
        MiniHelperTask task = taskId == null ? null : taskMapper.selectById(taskId);
        if (task == null) throw new BusinessException("任务不存在");
        return task;
    }

    private MiniHelperPairingBatch requirePairingBatch(Long batchId) {
        MiniHelperPairingBatch batch = batchId == null ? null : pairingBatchMapper.selectById(batchId);
        if (batch == null) throw new BusinessException("匹配批次不存在");
        return batch;
    }

    private void requireReadable(Long activityId, Long userId) {
        if (!activityAccessService.canManage(activityId, userId)
                && !activityAccessService.canParticipate(activityId, userId)) {
            activityAccessService.requireParticipant(activityId, userId);
        }
    }

    private String normalizeTaskStatus(String status) {
        String normalized = status == null || status.isBlank() ? "PENDING" : status.trim().toUpperCase(Locale.ROOT);
        if (!TASK_STATUSES.contains(normalized)) throw new BusinessException("任务状态不合法");
        return normalized;
    }

    private MiniHelperAssignmentService.PairingMode normalizePairingMode(String mode) {
        if (mode == null || mode.isBlank() || "ANGEL".equalsIgnoreCase(mode)) {
            return MiniHelperAssignmentService.PairingMode.RANDOM;
        }
        try {
            return MiniHelperAssignmentService.PairingMode.valueOf(mode.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException("匹配模式仅支持 RANDOM 或 GENDER");
        }
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Path exportDirectory() {
        try {
            Path directory = Paths.get(fileProperties.getExportDir()).toAbsolutePath().normalize();
            Files.createDirectories(directory);
            return directory;
        } catch (Exception exception) {
            throw new BusinessException("无法创建导出目录");
        }
    }

    private MiniHelperExportRecord saveExportRecord(Long activityId, Long sessionId, String type,
                                                     Path file, String fileName, String contentType,
                                                     Long userId) throws Exception {
        MiniHelperExportRecord record = new MiniHelperExportRecord();
        record.setActivityId(activityId);
        record.setSessionId(sessionId);
        record.setExportType(type);
        record.setFilePath(file.toString());
        record.setFileName(fileName);
        record.setContentType(contentType);
        record.setFileSize(Files.size(file));
        record.setCreatedBy(userId);
        record.setCreatedAt(LocalDateTime.now());
        exportRecordMapper.insert(record);
        return record;
    }

    private void writeWorkbook(Path file, MiniHelperSession session) throws Exception {
        Activity activity = requireActivity(session.getActivityId());
        List<ActivityMember> members = activeMembers(activity.getId());
        List<MiniHelperTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<MiniHelperTask>()
                .eq(MiniHelperTask::getSessionId, session.getId()).orderByAsc(MiniHelperTask::getId));
        try (Workbook workbook = new XSSFWorkbook(); OutputStream output = Files.newOutputStream(file)) {
            CellStyle header = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            header.setFont(font);

            Sheet overview = workbook.createSheet("活动概览");
            appendRow(overview, 0, List.of("字段", "内容"), header);
            appendRow(overview, 1, List.of("活动名称", nullToEmpty(activity.getTitle())), null);
            appendRow(overview, 2, List.of("地点", nullToEmpty(activity.getLocation())), null);
            appendRow(overview, 3, List.of("状态", nullToEmpty(activity.getStatus())), null);
            appendRow(overview, 4, List.of("成员数", String.valueOf(members.size())), null);

            Sheet memberSheet = workbook.createSheet("成员");
            appendRow(memberSheet, 0, List.of("用户ID", "花名", "姓名", "性别", "状态"), header);
            int rowIndex = 1;
            for (ActivityMember member : members) {
                SafeUserVO user = safeUser(member.getUserId(), activity.getId());
                appendRow(memberSheet, rowIndex++, List.of(String.valueOf(user.id()), nullToEmpty(user.nickname()),
                        nullToEmpty(user.realName()), user.gender(), nullToEmpty(member.getStatus())), null);
            }

            Sheet taskSheet = workbook.createSheet("任务");
            appendRow(taskSheet, 0, List.of("任务", "描述", "负责人", "状态", "截止时间"), header);
            rowIndex = 1;
            for (MiniHelperTask task : tasks) {
                String assignee = task.getAssigneeId() == null ? "" : safeUser(task.getAssigneeId(), activity.getId()).realName();
                appendRow(taskSheet, rowIndex++, List.of(task.getTitle(), nullToEmpty(task.getDescription()),
                        nullToEmpty(assignee), normalizeTaskStatus(task.getStatus()),
                        task.getDueTime() == null ? "" : task.getDueTime().toString()), null);
            }

            MiniHelperGroup latestGroup = groupMapper.selectOne(new LambdaQueryWrapper<MiniHelperGroup>()
                    .eq(MiniHelperGroup::getSessionId, session.getId())
                    .orderByDesc(MiniHelperGroup::getId).last("LIMIT 1"));
            if (latestGroup != null) {
                Sheet groupSheet = workbook.createSheet("最新分组");
                appendRow(groupSheet, 0, List.of("组号", "用户ID", "姓名"), header);
                rowIndex = 1;
                for (MiniHelperGroupMember groupMember : groupMemberMapper.selectList(
                        new LambdaQueryWrapper<MiniHelperGroupMember>()
                                .eq(MiniHelperGroupMember::getGroupId, latestGroup.getId())
                                .orderByAsc(MiniHelperGroupMember::getGroupNumber))) {
                    SafeUserVO user = safeUser(groupMember.getUserId(), activity.getId());
                    appendRow(groupSheet, rowIndex++, List.of(String.valueOf(groupMember.getGroupNumber()),
                            String.valueOf(user.id()), nullToEmpty(user.realName())), null);
                }
            }

            MiniHelperPairingBatch pairingBatch = pairingBatchMapper.selectOne(
                    new LambdaQueryWrapper<MiniHelperPairingBatch>()
                            .eq(MiniHelperPairingBatch::getSessionId, session.getId()).last("LIMIT 1"));
            if (pairingBatch != null) {
                Sheet pairingSheet = workbook.createSheet("天使主人");
                appendRow(pairingSheet, 0, List.of("成员ID", "成员", "主人ID", "主人", "模式"), header);
                rowIndex = 1;
                for (MiniHelperPairingResult result : pairingResultMapper.selectList(
                        new LambdaQueryWrapper<MiniHelperPairingResult>()
                                .eq(MiniHelperPairingResult::getBatchId, pairingBatch.getId())
                                .orderByAsc(MiniHelperPairingResult::getId))) {
                    SafeUserVO member = safeUser(result.getUserId(), activity.getId());
                    SafeUserVO master = safeUser(result.getPartnerId(), activity.getId());
                    appendRow(pairingSheet, rowIndex++, List.of(String.valueOf(member.id()),
                            nullToEmpty(member.realName()), String.valueOf(master.id()),
                            nullToEmpty(master.realName()), pairingBatch.getPairingType()), null);
                }
            }
            for (Sheet sheet : workbook) {
                int columns = sheet.getRow(0) == null ? 0 : sheet.getRow(0).getLastCellNum();
                for (int column = 0; column < columns; column++) sheet.autoSizeColumn(column);
            }
            workbook.write(output);
        }
    }

    private void appendRow(Sheet sheet, int rowIndex, List<String> values, CellStyle style) {
        Row row = sheet.createRow(rowIndex);
        for (int column = 0; column < values.size(); column++) {
            Cell cell = row.createCell(column);
            cell.setCellValue(nullToEmpty(values.get(column)));
            if (style != null) cell.setCellStyle(style);
        }
    }

    private void writeWorkbookAsDocument(Workbook workbook, XWPFDocument document) {
        DataFormatter formatter = new DataFormatter(Locale.CHINA);
        for (int sheetIndex = 0; sheetIndex < workbook.getNumberOfSheets(); sheetIndex++) {
            Sheet sheet = workbook.getSheetAt(sheetIndex);
            XWPFParagraph heading = document.createParagraph();
            XWPFRun headingRun = heading.createRun();
            headingRun.setBold(true);
            headingRun.setFontSize(16);
            headingRun.setText(sheet.getSheetName());
            int maxColumns = 0;
            for (Row row : sheet) maxColumns = Math.max(maxColumns, Math.max(0, row.getLastCellNum()));
            if (maxColumns <= 1) {
                for (Row row : sheet) {
                    String value = formatter.formatCellValue(row.getCell(0));
                    if (!value.isBlank()) document.createParagraph().createRun().setText(value);
                }
                continue;
            }
            for (int column = 1; column < maxColumns; column++) {
                XWPFParagraph recordHeading = document.createParagraph();
                XWPFRun recordRun = recordHeading.createRun();
                recordRun.setBold(true);
                String label = sheet.getRow(0) == null ? "" : formatter.formatCellValue(sheet.getRow(0).getCell(column));
                recordRun.setText(label.isBlank() ? "记录 " + column : label);
                for (Row row : sheet) {
                    String key = formatter.formatCellValue(row.getCell(0));
                    String value = formatter.formatCellValue(row.getCell(column));
                    if (key.isBlank() && value.isBlank()) continue;
                    XWPFParagraph line = document.createParagraph();
                    XWPFRun run = line.createRun();
                    run.setText((key.isBlank() ? "字段" : key) + "：" + value);
                }
            }
        }
    }

    private String sanitizeBaseName(String originalName) {
        String name = originalName.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        int dot = name.lastIndexOf('.');
        if (dot > 0) name = name.substring(0, dot);
        name = name.replaceAll("[^\\p{L}\\p{N}._-]", "_");
        if (name.isBlank()) name = "workbook";
        return name.length() > 80 ? name.substring(0, 80) : name;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
