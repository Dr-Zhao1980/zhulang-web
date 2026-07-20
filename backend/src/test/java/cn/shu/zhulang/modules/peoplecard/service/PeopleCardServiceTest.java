package cn.shu.zhulang.modules.peoplecard.service;

import cn.shu.zhulang.config.FileProperties;
import cn.shu.zhulang.modules.activity.entity.Activity;
import cn.shu.zhulang.modules.activity.entity.ActivityMember;
import cn.shu.zhulang.modules.activity.mapper.ActivityLeaderMapper;
import cn.shu.zhulang.modules.activity.mapper.ActivityMapper;
import cn.shu.zhulang.modules.activity.mapper.ActivityMemberMapper;
import cn.shu.zhulang.modules.activity.service.ActivityAccessService;
import cn.shu.zhulang.modules.auth.entity.SysUser;
import cn.shu.zhulang.modules.auth.mapper.SysUserMapper;
import cn.shu.zhulang.modules.file.entity.FileRecord;
import cn.shu.zhulang.modules.file.service.FileService;
import cn.shu.zhulang.modules.member.service.MemberService;
import cn.shu.zhulang.modules.peoplecard.dto.PeopleCardMessageRequest;
import cn.shu.zhulang.modules.peoplecard.dto.PeopleCardSaveRequest;
import cn.shu.zhulang.modules.peoplecard.entity.PeopleCardMessage;
import cn.shu.zhulang.modules.peoplecard.entity.PeopleCardSubmission;
import cn.shu.zhulang.modules.peoplecard.mapper.PeopleCardMessageMapper;
import cn.shu.zhulang.modules.peoplecard.mapper.PeopleCardSubmissionMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PeopleCardServiceTest {

    @Mock private ActivityAccessService activityAccessService;
    @Mock private ActivityMapper activityMapper;
    @Mock private ActivityMemberMapper activityMemberMapper;
    @Mock private ActivityLeaderMapper activityLeaderMapper;
    @Mock private SysUserMapper userMapper;
    @Mock private MemberService memberService;
    @Mock private PeopleCardSubmissionMapper submissionMapper;
    @Mock private PeopleCardMessageMapper messageMapper;
    @Mock private FileService fileService;
    @Mock private FileProperties fileProperties;
    @Mock private PeopleCardImageValidator imageValidator;

    @InjectMocks private PeopleCardService service;

    @Test
    void saveUpdatesOnlyTheCurrentUsersSubmissionAndReplacesMessages(@TempDir Path uploadDir) throws Exception {
        long activityId = 12L;
        long currentUserId = 7L;
        long targetUserId = 8L;

        Activity activity = new Activity();
        activity.setId(activityId);
        when(activityMapper.selectById(activityId)).thenReturn(activity);

        ActivityMember currentMember = member(activityId, currentUserId);
        ActivityMember targetMember = member(activityId, targetUserId);
        when(activityMemberMapper.selectList(any())).thenReturn(List.of(currentMember, targetMember));
        when(activityLeaderMapper.selectList(any())).thenReturn(List.of());

        SysUser currentUser = user(currentUserId, "逐浪甲");
        SysUser targetUser = user(targetUserId, "逐浪乙");
        when(userMapper.selectBatchIds(anyCollection())).thenReturn(List.of(currentUser, targetUser));
        Path photoPath = uploadDir.resolve("photo.png");
        Files.write(photoPath, new byte[]{1, 2, 3});
        PeopleCardSubmission existing = new PeopleCardSubmission();
        existing.setId(101L);
        existing.setActivityId(activityId);
        existing.setUserId(currentUserId);
        existing.setPhotoFileId(500L);
        when(submissionMapper.selectOne(any())).thenReturn(existing);
        FileRecord photo = new FileRecord();
        photo.setId(500L);
        photo.setModule("people-card-photo");
        photo.setRefId(activityId);
        photo.setUploadedBy(currentUserId);
        photo.setMimeType("image/png");
        photo.setFilePath(photoPath.toString());
        when(fileService.getById(500L)).thenReturn(photo);
        when(fileProperties.getUploadDir()).thenReturn(uploadDir.toString());
        when(messageMapper.selectList(any())).thenReturn(List.of());

        PeopleCardSaveRequest request = new PeopleCardSaveRequest();
        request.setDisplayName("  海浪  ");
        request.setMessageToAll("  一起出发  ");
        PeopleCardMessageRequest message = new PeopleCardMessageRequest();
        message.setTargetUserId(targetUserId);
        message.setContent("  山顶见  ");
        request.setMessages(List.of(message));

        var saved = service.save(activityId, currentUserId, request);

        verify(activityAccessService).requireParticipant(activityId, currentUserId);
        ArgumentCaptor<PeopleCardSubmission> submissionCaptor = ArgumentCaptor.forClass(PeopleCardSubmission.class);
        verify(submissionMapper).updateById(submissionCaptor.capture());
        assertEquals(activityId, submissionCaptor.getValue().getActivityId());
        assertEquals(currentUserId, submissionCaptor.getValue().getUserId());
        assertEquals("海浪", submissionCaptor.getValue().getDisplayName());
        assertEquals("一起出发", submissionCaptor.getValue().getMessageToAll());
        assertEquals(500L, submissionCaptor.getValue().getPhotoFileId());
        assertNotNull(submissionCaptor.getValue().getSubmittedAt());

        verify(messageMapper).delete(any());
        ArgumentCaptor<PeopleCardMessage> messageCaptor = ArgumentCaptor.forClass(PeopleCardMessage.class);
        verify(messageMapper).insert(messageCaptor.capture());
        assertEquals(101L, messageCaptor.getValue().getSubmissionId());
        assertEquals(targetUserId, messageCaptor.getValue().getTargetUserId());
        assertEquals("山顶见", messageCaptor.getValue().getContent());
        assertEquals(101L, saved.id());
        assertEquals(currentUserId, submissionCaptor.getValue().getUserId());
    }

    @Test
    void managerWhoIsNotParticipantCanOpenReadOnlyContext() {
        long activityId = 21L;
        long adminId = 99L;
        Activity activity = new Activity();
        activity.setId(activityId);
        activity.setTitle("管理员查看活动");
        when(activityAccessService.canParticipate(activityId, adminId)).thenReturn(false);
        when(activityAccessService.canManage(activityId, adminId)).thenReturn(true);
        when(activityMapper.selectById(activityId)).thenReturn(activity);
        when(activityMemberMapper.selectList(any())).thenReturn(List.of());
        when(activityLeaderMapper.selectList(any())).thenReturn(List.of());

        var context = service.context(activityId, adminId);

        assertTrue(context.canManage());
        assertFalse(context.participant());
        assertNull(context.submission());
        assertTrue(context.members().isEmpty());
    }

    @Test
    void replacingPhotoDeletesPreviousOwnedPhoto(@TempDir Path uploadDir) throws Exception {
        long activityId = 22L;
        long userId = 7L;
        Activity activity = new Activity();
        activity.setId(activityId);
        when(activityMapper.selectById(activityId)).thenReturn(activity);
        when(activityMemberMapper.selectList(any())).thenReturn(List.of(member(activityId, userId)));
        when(activityLeaderMapper.selectList(any())).thenReturn(List.of());
        when(userMapper.selectBatchIds(anyCollection())).thenReturn(List.of(user(userId, "逐浪甲")));

        PeopleCardSubmission existing = new PeopleCardSubmission();
        existing.setId(102L);
        existing.setActivityId(activityId);
        existing.setUserId(userId);
        existing.setDisplayName("逐浪甲");
        existing.setPhotoFileId(500L);
        existing.setSubmittedAt(LocalDateTime.now().minusDays(1));
        when(submissionMapper.selectOne(any())).thenReturn(existing);

        Path newPhotoPath = Files.write(uploadDir.resolve("new-photo.png"), new byte[]{1, 2, 3});
        FileRecord newPhoto = new FileRecord();
        newPhoto.setId(501L);
        newPhoto.setOriginalName("new-photo.png");
        newPhoto.setModule("people-card-photo");
        newPhoto.setRefId(activityId);
        newPhoto.setUploadedBy(userId);
        newPhoto.setMimeType("image/png");
        newPhoto.setFilePath(newPhotoPath.toString());
        when(fileService.upload(any(), org.mockito.ArgumentMatchers.eq("people-card-photo"),
                org.mockito.ArgumentMatchers.eq(activityId), org.mockito.ArgumentMatchers.eq(userId)))
                .thenReturn(newPhoto);
        when(fileService.getById(501L)).thenReturn(newPhoto);
        when(fileProperties.getUploadDir()).thenReturn(uploadDir.toString());
        when(messageMapper.selectList(any())).thenReturn(List.of());

        var saved = service.uploadPhoto(activityId, userId,
                new org.springframework.mock.web.MockMultipartFile(
                        "photo", "new-photo.png", "image/png", new byte[]{1, 2, 3}));

        assertEquals(501L, existing.getPhotoFileId());
        assertTrue(saved.photoPresent());
        verify(fileService).deleteManagedFile(500L, "people-card-photo", activityId, userId);
        assertNotNull(existing.getSubmittedAt());
    }

    @Test
    void firstPhotoUploadCreatesDraftButDoesNotMarkSubmissionComplete(@TempDir Path uploadDir) throws Exception {
        long activityId = 24L;
        long userId = 7L;
        Activity activity = new Activity();
        activity.setId(activityId);
        when(activityMapper.selectById(activityId)).thenReturn(activity);
        when(activityMemberMapper.selectList(any())).thenReturn(List.of(member(activityId, userId)));
        when(activityLeaderMapper.selectList(any())).thenReturn(List.of());
        when(userMapper.selectBatchIds(anyCollection())).thenReturn(List.of(user(userId, "逐浪甲")));
        when(submissionMapper.selectOne(any())).thenReturn(null);

        Path photoPath = Files.write(uploadDir.resolve("first-photo.png"), new byte[]{1, 2, 3});
        FileRecord photo = new FileRecord();
        photo.setId(701L);
        photo.setOriginalName("first-photo.png");
        photo.setModule("people-card-photo");
        photo.setRefId(activityId);
        photo.setUploadedBy(userId);
        photo.setMimeType("image/png");
        photo.setFilePath(photoPath.toString());
        when(fileService.upload(any(), org.mockito.ArgumentMatchers.eq("people-card-photo"),
                org.mockito.ArgumentMatchers.eq(activityId), org.mockito.ArgumentMatchers.eq(userId)))
                .thenReturn(photo);
        when(fileService.getById(701L)).thenReturn(photo);
        when(fileProperties.getUploadDir()).thenReturn(uploadDir.toString());
        when(messageMapper.selectList(any())).thenReturn(List.of());

        service.uploadPhoto(activityId, userId,
                new org.springframework.mock.web.MockMultipartFile(
                        "photo", "first-photo.png", "image/png", new byte[]{1, 2, 3}));

        ArgumentCaptor<PeopleCardSubmission> draftCaptor = ArgumentCaptor.forClass(PeopleCardSubmission.class);
        verify(submissionMapper).insert(draftCaptor.capture());
        assertNull(draftCaptor.getValue().getSubmittedAt());
    }

    @Test
    void failedPhotoReplacementDiscardsNewUpload() throws Exception {
        long activityId = 23L;
        long userId = 7L;
        Activity activity = new Activity();
        activity.setId(activityId);
        when(activityMapper.selectById(activityId)).thenReturn(activity);
        when(activityMemberMapper.selectList(any())).thenReturn(List.of(member(activityId, userId)));
        when(activityLeaderMapper.selectList(any())).thenReturn(List.of());
        when(userMapper.selectBatchIds(anyCollection())).thenReturn(List.of(user(userId, "逐浪甲")));
        PeopleCardSubmission existing = new PeopleCardSubmission();
        existing.setId(103L);
        existing.setActivityId(activityId);
        existing.setUserId(userId);
        existing.setPhotoFileId(600L);
        when(submissionMapper.selectOne(any())).thenReturn(existing);
        FileRecord newPhoto = new FileRecord();
        newPhoto.setId(601L);
        when(fileService.upload(any(), org.mockito.ArgumentMatchers.eq("people-card-photo"),
                org.mockito.ArgumentMatchers.eq(activityId), org.mockito.ArgumentMatchers.eq(userId)))
                .thenReturn(newPhoto);
        when(submissionMapper.updateById(existing)).thenThrow(new IllegalStateException("database unavailable"));

        assertThrows(IllegalStateException.class, () -> service.uploadPhoto(activityId, userId,
                new org.springframework.mock.web.MockMultipartFile(
                        "photo", "new-photo.png", "image/png", new byte[]{1, 2, 3})));

        verify(fileService).discardUpload(newPhoto);
    }

    private ActivityMember member(long activityId, long userId) {
        ActivityMember member = new ActivityMember();
        member.setActivityId(activityId);
        member.setUserId(userId);
        member.setStatus("registered");
        return member;
    }

    private SysUser user(long id, String nickname) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setUsername("member" + id + "@example.com");
        user.setRealName(nickname);
        user.setNickname(nickname);
        user.setStatus(1);
        return user;
    }
}
