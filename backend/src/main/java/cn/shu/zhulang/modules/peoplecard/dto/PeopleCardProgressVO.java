package cn.shu.zhulang.modules.peoplecard.dto;

import cn.shu.zhulang.modules.member.dto.MemberSummaryVO;

import java.util.List;

public record PeopleCardProgressVO(
        int total,
        int submittedCount,
        int pendingCount,
        List<MemberSummaryVO> submittedMembers,
        List<MemberSummaryVO> pendingMembers
) {
}
