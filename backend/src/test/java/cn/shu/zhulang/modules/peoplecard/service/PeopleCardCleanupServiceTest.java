package cn.shu.zhulang.modules.peoplecard.service;

import cn.shu.zhulang.modules.file.service.FileService;
import cn.shu.zhulang.modules.peoplecard.entity.PeopleCardSubmission;
import cn.shu.zhulang.modules.peoplecard.mapper.PeopleCardMessageMapper;
import cn.shu.zhulang.modules.peoplecard.mapper.PeopleCardSubmissionMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PeopleCardCleanupServiceTest {

    @Test
    void cleanupRemovesMessagesSubmissionsAndOwnedPhotos() {
        PeopleCardSubmissionMapper submissions = mock(PeopleCardSubmissionMapper.class);
        PeopleCardMessageMapper messages = mock(PeopleCardMessageMapper.class);
        FileService files = mock(FileService.class);
        PeopleCardCleanupService service = new PeopleCardCleanupService(submissions, messages, files);
        PeopleCardSubmission submission = new PeopleCardSubmission();
        submission.setId(10L);
        submission.setActivityId(3L);
        submission.setUserId(8L);
        submission.setPhotoFileId(12L);
        when(submissions.selectList(any())).thenReturn(List.of(submission));

        service.cleanupActivity(3L);

        verify(messages).delete(any());
        verify(submissions).delete(any());
        verify(files).deleteManagedFile(12L, "people-card-photo", 3L, 8L);
    }
}
