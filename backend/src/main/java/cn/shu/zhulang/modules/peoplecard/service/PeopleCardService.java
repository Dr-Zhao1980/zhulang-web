package cn.shu.zhulang.modules.peoplecard.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.config.FileProperties;
import cn.shu.zhulang.modules.activity.entity.Activity;
import cn.shu.zhulang.modules.activity.entity.ActivityLeader;
import cn.shu.zhulang.modules.activity.entity.ActivityMember;
import cn.shu.zhulang.modules.activity.mapper.ActivityLeaderMapper;
import cn.shu.zhulang.modules.activity.mapper.ActivityMapper;
import cn.shu.zhulang.modules.activity.mapper.ActivityMemberMapper;
import cn.shu.zhulang.modules.activity.service.ActivityAccessService;
import cn.shu.zhulang.modules.auth.entity.SysUser;
import cn.shu.zhulang.modules.auth.mapper.SysUserMapper;
import cn.shu.zhulang.modules.file.entity.FileRecord;
import cn.shu.zhulang.modules.file.service.FileService;
import cn.shu.zhulang.modules.member.dto.MemberSummaryVO;
import cn.shu.zhulang.modules.member.service.MemberProfileRules;
import cn.shu.zhulang.modules.member.service.MemberService;
import cn.shu.zhulang.modules.peoplecard.dto.*;
import cn.shu.zhulang.modules.peoplecard.entity.PeopleCardMessage;
import cn.shu.zhulang.modules.peoplecard.entity.PeopleCardSubmission;
import cn.shu.zhulang.modules.peoplecard.mapper.PeopleCardMessageMapper;
import cn.shu.zhulang.modules.peoplecard.mapper.PeopleCardSubmissionMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
public class PeopleCardService {

    private static final String PHOTO_MODULE = "people-card-photo";
    private static final Set<String> VALID_PHOTO_MIME_TYPES = Set.of("image/jpeg", "image/jpg", "image/png", "image/gif");

    private final ActivityAccessService activityAccessService;
    private final ActivityMapper activityMapper;
    private final ActivityMemberMapper activityMemberMapper;
    private final ActivityLeaderMapper activityLeaderMapper;
    private final SysUserMapper userMapper;
    private final MemberService memberService;
    private final PeopleCardSubmissionMapper submissionMapper;
    private final PeopleCardMessageMapper messageMapper;
    private final FileService fileService;
    private final FileProperties fileProperties;
    private final PeopleCardImageValidator imageValidator;

    public List<PeopleCardActivityVO> listActivities(Long userId) {
        return activityAccessService.listAccessibleActivities(userId).stream()
                .map(activity -> new PeopleCardActivityVO(
                        activity.getId(), activity.getTitle(), activity.getStatus(),
                        activity.getStartTime(), activity.getEndTime(),
                        activityAccessService.canManage(activity.getId(), userId),
                        activityAccessService.canParticipate(activity.getId(), userId)))
                .toList();
    }

    public PeopleCardContextVO context(Long activityId, Long userId) {
        Activity activity = requireActivity(activityId);
        boolean participant = activityAccessService.canParticipate(activityId, userId);
        boolean canManage = activityAccessService.canManage(activityId, userId);
        if (!participant && !canManage) {
            throw new BusinessException(403, "你不属于该活动，无权访问");
        }
        List<SysUser> users = loadActivityUsers(activity);
        PeopleCardSubmission submission = participant ? findSubmission(activityId, userId) : null;
        return new PeopleCardContextVO(
                activityId,
                activity.getTitle(),
                canManage,
                participant,
                users.stream().map(memberService::toSummary).toList(),
                submission == null ? null : toSubmissionVO(submission));
    }

    @Transactional
    public PeopleCardSubmissionVO save(Long activityId, Long userId, PeopleCardSaveRequest request) {
        activityAccessService.requireParticipant(activityId, userId);
        Activity activity = requireActivity(activityId);
        Set<Long> allowedUserIds = loadActivityUsers(activity).stream().map(SysUser::getId).collect(Collectors.toSet());
        if (!allowedUserIds.contains(userId)) {
            throw new BusinessException(403, "当前账号不在活动人物贴名单中");
        }

        List<PeopleCardMessageRequest> requestedMessages = request.getMessages() == null
                ? List.of() : request.getMessages();
        Set<Long> seenTargets = new HashSet<>();
        for (PeopleCardMessageRequest message : requestedMessages) {
            if (message == null || message.getTargetUserId() == null) {
                throw new BusinessException("寄语目标成员不能为空");
            }
            if (!allowedUserIds.contains(message.getTargetUserId())) {
                throw new BusinessException("寄语目标不属于当前活动");
            }
            if (!seenTargets.add(message.getTargetUserId())) {
                throw new BusinessException("同一成员只能填写一条寄语");
            }
        }

        PeopleCardSubmission submission = findSubmission(activityId, userId);
        if (submission == null || findValidPhotoRecord(submission) == null) {
            throw new BusinessException("请先上传照片再保存人物贴");
        }
        LocalDateTime now = LocalDateTime.now();
        submission.setDisplayName(MemberProfileRules.requireText(request.getDisplayName(), "人物贴显示名不能为空"));
        submission.setMessageToAll(MemberProfileRules.trimToNull(request.getMessageToAll()));
        submission.setSubmittedAt(now);
        submission.setUpdatedAt(now);
        submissionMapper.updateById(submission);

        messageMapper.delete(new LambdaQueryWrapper<PeopleCardMessage>()
                .eq(PeopleCardMessage::getSubmissionId, submission.getId()));
        for (PeopleCardMessageRequest requested : requestedMessages) {
            String content = MemberProfileRules.trimToNull(requested.getContent());
            if (content == null) continue;
            PeopleCardMessage message = new PeopleCardMessage();
            message.setSubmissionId(submission.getId());
            message.setTargetUserId(requested.getTargetUserId());
            message.setContent(content);
            message.setCreatedAt(now);
            message.setUpdatedAt(now);
            messageMapper.insert(message);
        }
        return toSubmissionVO(submission);
    }

    @Transactional
    public PeopleCardSubmissionVO uploadPhoto(Long activityId, Long userId, MultipartFile photo) throws Exception {
        activityAccessService.requireParticipant(activityId, userId);
        Activity activity = requireActivity(activityId);
        SysUser user = loadActivityUsers(activity).stream()
                .filter(candidate -> candidate.getId().equals(userId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(403, "当前账号不在活动人物贴名单中"));
        imageValidator.validate(photo);
        FileRecord record = null;
        try {
            record = fileService.upload(photo, PHOTO_MODULE, activityId, userId);

            LocalDateTime now = LocalDateTime.now();
            PeopleCardSubmission submission = findSubmission(activityId, userId);
            Long previousPhotoFileId = submission == null ? null : submission.getPhotoFileId();
            if (submission == null) {
                submission = new PeopleCardSubmission();
                submission.setActivityId(activityId);
                submission.setUserId(userId);
                submission.setDisplayName(MemberProfileRules.normalizeNickname(user.getNickname(), user.getRealName()));
                submission.setCreatedAt(now);
            }
            submission.setPhotoFileId(record.getId());
            submission.setUpdatedAt(now);
            if (submission.getId() == null) submissionMapper.insert(submission);
            else submissionMapper.updateById(submission);

            PeopleCardSubmissionVO result = toSubmissionVO(submission);
            if (previousPhotoFileId != null && !previousPhotoFileId.equals(record.getId())) {
                fileService.deleteManagedFile(previousPhotoFileId, PHOTO_MODULE, activityId, userId);
            }
            return result;
        } catch (Exception error) {
            if (record != null) {
                try {
                    fileService.discardUpload(record);
                } catch (Exception ignored) {
                    // Preserve the original failure; rollback synchronization also retries physical cleanup.
                }
            }
            throw error;
        }
    }

    public PhotoDownload myPhoto(Long activityId, Long userId) {
        activityAccessService.requireParticipant(activityId, userId);
        PeopleCardSubmission submission = findSubmission(activityId, userId);
        if (submission == null || submission.getPhotoFileId() == null) {
            throw new BusinessException(404, "尚未上传人物贴照片");
        }
        FileRecord record = requireValidPhotoRecord(submission);
        String originalName = MemberProfileRules.trimToNull(record.getOriginalName());
        if (originalName == null) originalName = "人物贴照片." + photoExtension(record);
        return new PhotoDownload(Path.of(record.getFilePath()), originalName, canonicalPhotoMime(record.getMimeType()));
    }

    public PeopleCardProgressVO progress(Long activityId, Long userId) {
        activityAccessService.requireManager(activityId, userId);
        Activity activity = requireActivity(activityId);
        List<SysUser> users = loadActivityUsers(activity);
        Set<Long> completed = submissionMapper.selectList(new LambdaQueryWrapper<PeopleCardSubmission>()
                        .eq(PeopleCardSubmission::getActivityId, activityId)).stream()
                .filter(this::isCompleteSubmission)
                .map(PeopleCardSubmission::getUserId)
                .collect(Collectors.toSet());
        List<MemberSummaryVO> submitted = users.stream().filter(user -> completed.contains(user.getId()))
                .map(memberService::toSummary).toList();
        List<MemberSummaryVO> pending = users.stream().filter(user -> !completed.contains(user.getId()))
                .map(memberService::toSummary).toList();
        return new PeopleCardProgressVO(users.size(), submitted.size(), pending.size(), submitted, pending);
    }

    public ExportBundle export(Long activityId, Long userId) throws IOException {
        activityAccessService.requireManager(activityId, userId);
        Activity activity = requireActivity(activityId);
        List<SysUser> activityUsers = loadActivityUsers(activity);
        Set<Long> allowedUserIds = activityUsers.stream().map(SysUser::getId).collect(Collectors.toSet());
        List<PeopleCardSubmission> submissions = submissionMapper.selectList(
                        new LambdaQueryWrapper<PeopleCardSubmission>()
                                .eq(PeopleCardSubmission::getActivityId, activityId)
                                .orderByAsc(PeopleCardSubmission::getUserId)).stream()
                .filter(submission -> allowedUserIds.contains(submission.getUserId()))
                .filter(this::isCompleteSubmission)
                .toList();
        Map<Long, PeopleCardSubmission> submissionsById = submissions.stream()
                .collect(Collectors.toMap(PeopleCardSubmission::getId, Function.identity()));
        List<PeopleCardMessage> messages = submissionsById.isEmpty() ? List.of()
                : messageMapper.selectList(new LambdaQueryWrapper<PeopleCardMessage>()
                        .in(PeopleCardMessage::getSubmissionId, submissionsById.keySet())
                        .orderByAsc(PeopleCardMessage::getSubmissionId)
                        .orderByAsc(PeopleCardMessage::getTargetUserId));

        Path exportDir = Paths.get(fileProperties.getExportDir()).toAbsolutePath().normalize();
        Files.createDirectories(exportDir);
        Path workDir = Files.createTempDirectory(exportDir, "people-card-" + activityId + "-");
        Path documentPath = workDir.resolve("人物贴.docx");
        String safeActivityName = safeFilename(activity.getTitle(), "活动" + activityId);
        Path zipPath = exportDir.resolve("people_cards_" + activityId + "_" + UUID.randomUUID() + ".zip").normalize();
        if (!zipPath.startsWith(exportDir)) throw new BusinessException("非法导出路径");

        try {
            writeDocument(documentPath, activity, activityUsers, submissions, messages);
            writeZip(zipPath, documentPath, safeActivityName, submissions);
            String downloadName = safeActivityName + "_人物贴.zip";
            return new ExportBundle(zipPath, downloadName, Files.size(zipPath));
        } catch (Exception error) {
            Files.deleteIfExists(zipPath);
            if (error instanceof IOException io) throw io;
            if (error instanceof RuntimeException runtime) throw runtime;
            throw new IOException("人物贴导出失败", error);
        } finally {
            Files.deleteIfExists(documentPath);
            Files.deleteIfExists(workDir);
        }
    }

    private void writeDocument(Path documentPath, Activity activity, List<SysUser> activityUsers,
                               List<PeopleCardSubmission> submissions, List<PeopleCardMessage> messages)
            throws IOException {
        Map<Long, PeopleCardSubmission> submissionById = submissions.stream()
                .collect(Collectors.toMap(PeopleCardSubmission::getId, Function.identity()));
        try (XWPFDocument document = new XWPFDocument();
             OutputStream output = Files.newOutputStream(documentPath, StandardOpenOption.CREATE_NEW)) {
            XWPFParagraph title = document.createParagraph();
            title.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun titleRun = title.createRun();
            titleRun.setText(activity.getTitle() + "人物贴");
            titleRun.setBold(true);
            titleRun.setFontFamily("宋体");
            titleRun.setFontSize(24);

            addHeading(document, "to 大家/这条线");
            boolean hasMessageToAll = false;
            for (PeopleCardSubmission submission : submissions) {
                String content = MemberProfileRules.trimToNull(submission.getMessageToAll());
                if (content == null) continue;
                addMessage(document, submission.getDisplayName(), content);
                hasMessageToAll = true;
            }
            if (!hasMessageToAll) addPlainText(document, "暂无寄语");

            for (SysUser target : activityUsers) {
                addHeading(document, "to " + displayName(target));
                boolean found = false;
                for (PeopleCardMessage message : messages) {
                    if (!target.getId().equals(message.getTargetUserId())) continue;
                    PeopleCardSubmission author = submissionById.get(message.getSubmissionId());
                    if (author == null || MemberProfileRules.trimToNull(message.getContent()) == null) continue;
                    addMessage(document, author.getDisplayName(), message.getContent());
                    found = true;
                }
                if (!found) addPlainText(document, "暂无寄语");
            }
            document.write(output);
        }
    }

    private void writeZip(Path zipPath, Path documentPath, String safeActivityName,
                          List<PeopleCardSubmission> submissions) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(zipPath, StandardOpenOption.CREATE_NEW))) {
            addZipFile(zip, documentPath, safeActivityName + "_人物贴.docx");
            for (PeopleCardSubmission submission : submissions) {
                FileRecord photo = findValidPhotoRecord(submission);
                if (photo == null) continue;
                String extension = photoExtension(photo);
                String entryName = "photos/" + submission.getUserId() + "_"
                        + safeFilename(submission.getDisplayName(), "成员") + "." + extension;
                addZipFile(zip, Path.of(photo.getFilePath()), entryName);
            }
        }
    }

    private void addZipFile(ZipOutputStream zip, Path source, String entryName) throws IOException {
        ZipEntry entry = new ZipEntry(entryName.replace('\\', '_').replace("../", "_"));
        zip.putNextEntry(entry);
        Files.copy(source, zip);
        zip.closeEntry();
    }

    private void addHeading(XWPFDocument document, String text) {
        XWPFParagraph paragraph = document.createParagraph();
        XWPFRun run = paragraph.createRun();
        run.setText(text);
        run.setBold(true);
        run.setFontFamily("宋体");
        run.setFontSize(15);
    }

    private void addMessage(XWPFDocument document, String author, String content) {
        XWPFParagraph paragraph = document.createParagraph();
        XWPFRun authorRun = paragraph.createRun();
        authorRun.setText(MemberProfileRules.requireText(author, "人物贴显示名不能为空") + "：");
        authorRun.setBold(true);
        XWPFRun contentRun = paragraph.createRun();
        contentRun.setText(content);
    }

    private void addPlainText(XWPFDocument document, String text) {
        document.createParagraph().createRun().setText(text);
    }

    private PeopleCardSubmissionVO toSubmissionVO(PeopleCardSubmission submission) {
        List<PeopleCardMessageVO> messages = messageMapper.selectList(new LambdaQueryWrapper<PeopleCardMessage>()
                        .eq(PeopleCardMessage::getSubmissionId, submission.getId())
                        .orderByAsc(PeopleCardMessage::getTargetUserId)).stream()
                .map(message -> new PeopleCardMessageVO(message.getTargetUserId(), message.getContent()))
                .toList();
        boolean photoPresent = findValidPhotoRecord(submission) != null;
        String photoUrl = photoPresent ? "/api/people-cards/activities/" + submission.getActivityId() + "/photo" : null;
        return new PeopleCardSubmissionVO(
                submission.getId(), submission.getActivityId(), submission.getDisplayName(),
                submission.getMessageToAll(), photoPresent, photoUrl, messages, submission.getUpdatedAt());
    }

    private List<SysUser> loadActivityUsers(Activity activity) {
        LinkedHashSet<Long> userIds = activityMemberMapper.selectList(new LambdaQueryWrapper<ActivityMember>()
                        .eq(ActivityMember::getActivityId, activity.getId())
                        .and(q -> q.isNull(ActivityMember::getStatus)
                                .or().notIn(ActivityMember::getStatus, "cancelled", "CANCELLED"))
                        .orderByAsc(ActivityMember::getId)).stream()
                .map(ActivityMember::getUserId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (activity.getCreatedBy() != null) userIds.add(activity.getCreatedBy());
        if (activity.getLeaderId() != null) userIds.add(activity.getLeaderId());
        activityLeaderMapper.selectList(new LambdaQueryWrapper<ActivityLeader>()
                        .eq(ActivityLeader::getActivityId, activity.getId())
                        .orderByAsc(ActivityLeader::getId)).stream()
                .map(ActivityLeader::getUserId)
                .forEach(userIds::add);
        if (userIds.isEmpty()) return List.of();
        Map<Long, SysUser> usersById = userMapper.selectBatchIds(userIds).stream()
                .filter(user -> user.getStatus() != null && user.getStatus() == 1)
                .collect(Collectors.toMap(SysUser::getId, Function.identity()));
        return userIds.stream().map(usersById::get).filter(Objects::nonNull).toList();
    }

    private Activity requireActivity(Long activityId) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) throw new BusinessException("活动不存在");
        return activity;
    }

    private PeopleCardSubmission findSubmission(Long activityId, Long userId) {
        return submissionMapper.selectOne(new LambdaQueryWrapper<PeopleCardSubmission>()
                .eq(PeopleCardSubmission::getActivityId, activityId)
                .eq(PeopleCardSubmission::getUserId, userId)
                .last("LIMIT 1"));
    }

    private boolean isCompleteSubmission(PeopleCardSubmission submission) {
        return submission.getSubmittedAt() != null
                && MemberProfileRules.trimToNull(submission.getDisplayName()) != null
                && findValidPhotoRecord(submission) != null;
    }

    private FileRecord requireValidPhotoRecord(PeopleCardSubmission submission) {
        FileRecord record = findValidPhotoRecord(submission);
        if (record == null) throw new BusinessException(404, "人物贴照片不存在或已失效");
        return record;
    }

    private FileRecord findValidPhotoRecord(PeopleCardSubmission submission) {
        if (submission == null || submission.getPhotoFileId() == null) return null;
        FileRecord record;
        try {
            record = fileService.getById(submission.getPhotoFileId());
        } catch (BusinessException ignored) {
            return null;
        }
        if (!PHOTO_MODULE.equals(record.getModule())
                || !Objects.equals(submission.getActivityId(), record.getRefId())
                || !Objects.equals(submission.getUserId(), record.getUploadedBy())
                || !VALID_PHOTO_MIME_TYPES.contains(normalizeMime(record.getMimeType()))) return null;
        try {
            Path uploadDir = Paths.get(fileProperties.getUploadDir()).toAbsolutePath().normalize();
            Path filePath = Paths.get(record.getFilePath()).toAbsolutePath().normalize();
            if (!filePath.startsWith(uploadDir) || !Files.isRegularFile(filePath)
                    || Files.size(filePath) > PeopleCardImageValidator.MAX_PHOTO_SIZE) return null;
        } catch (Exception ignored) {
            return null;
        }
        return record;
    }

    private String canonicalPhotoMime(String mimeType) {
        String normalized = normalizeMime(mimeType);
        return "image/jpg".equals(normalized) ? "image/jpeg" : normalized;
    }

    private String normalizeMime(String mimeType) {
        if (mimeType == null) return "";
        int semicolon = mimeType.indexOf(';');
        String value = semicolon >= 0 ? mimeType.substring(0, semicolon) : mimeType;
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private String photoExtension(FileRecord record) {
        String name = record.getOriginalName() == null ? "" : record.getOriginalName();
        int dot = name.lastIndexOf('.');
        String extension = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (Set.of("jpg", "jpeg", "png", "gif").contains(extension)) return extension;
        return switch (canonicalPhotoMime(record.getMimeType())) {
            case "image/png" -> "png";
            case "image/gif" -> "gif";
            default -> "jpg";
        };
    }

    private String displayName(SysUser user) {
        String nickname = MemberProfileRules.trimToNull(user.getNickname());
        if (nickname != null) return nickname;
        String realName = MemberProfileRules.trimToNull(user.getRealName());
        return realName != null ? realName : "成员" + user.getId();
    }

    private String safeFilename(String value, String fallback) {
        String normalized = MemberProfileRules.trimToNull(value);
        if (normalized == null) normalized = fallback;
        normalized = normalized.replaceAll("[\\\\/:*?\"<>|\\r\\n\\t]", "_")
                .replace("..", "_").trim();
        if (normalized.isEmpty()) normalized = fallback;
        return normalized.length() > 80 ? normalized.substring(0, 80) : normalized;
    }

    public record PhotoDownload(Path path, String originalName, String contentType) {
    }

    public record ExportBundle(Path path, String fileName, long size) {
    }
}
