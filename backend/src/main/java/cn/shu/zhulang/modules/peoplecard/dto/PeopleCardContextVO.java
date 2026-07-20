package cn.shu.zhulang.modules.peoplecard.dto;

import cn.shu.zhulang.modules.member.dto.MemberSummaryVO;

import java.util.List;

public record PeopleCardContextVO(
        Long activityId,
        String activityTitle,
        boolean canManage,
        boolean participant,
        List<MemberSummaryVO> members,
        PeopleCardSubmissionVO submission
) {
}
