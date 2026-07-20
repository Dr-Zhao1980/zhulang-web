package cn.shu.zhulang.modules.peoplecard.service;

import cn.shu.zhulang.common.exception.BusinessException;
import cn.shu.zhulang.modules.file.service.FileService;
import cn.shu.zhulang.modules.peoplecard.entity.PeopleCardMessage;
import cn.shu.zhulang.modules.peoplecard.entity.PeopleCardSubmission;
import cn.shu.zhulang.modules.peoplecard.mapper.PeopleCardMessageMapper;
import cn.shu.zhulang.modules.peoplecard.mapper.PeopleCardSubmissionMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Owns cleanup of people-card rows and photos when an activity is removed.
 * Call {@link #cleanupActivity(Long)} before deleting the activity row.
 */
@Service
@RequiredArgsConstructor
public class PeopleCardCleanupService {

    private static final String PHOTO_MODULE = "people-card-photo";

    private final PeopleCardSubmissionMapper submissionMapper;
    private final PeopleCardMessageMapper messageMapper;
    private final FileService fileService;

    @Transactional
    public void cleanupActivity(Long activityId) {
        if (activityId == null) return;
        List<PeopleCardSubmission> submissions = submissionMapper.selectList(
                new LambdaQueryWrapper<PeopleCardSubmission>()
                        .eq(PeopleCardSubmission::getActivityId, activityId));
        List<Long> submissionIds = submissions.stream()
                .map(PeopleCardSubmission::getId)
                .filter(id -> id != null)
                .toList();
        if (!submissionIds.isEmpty()) {
            messageMapper.delete(new LambdaQueryWrapper<PeopleCardMessage>()
                    .in(PeopleCardMessage::getSubmissionId, submissionIds));
        }
        submissionMapper.delete(new LambdaQueryWrapper<PeopleCardSubmission>()
                .eq(PeopleCardSubmission::getActivityId, activityId));

        for (PeopleCardSubmission submission : submissions) {
            if (submission.getPhotoFileId() == null) continue;
            try {
                fileService.deleteManagedFile(submission.getPhotoFileId(), PHOTO_MODULE,
                        activityId, submission.getUserId());
            } catch (BusinessException ignored) {
                // Never delete a record whose ownership metadata does not match this submission.
            }
        }
    }
}
