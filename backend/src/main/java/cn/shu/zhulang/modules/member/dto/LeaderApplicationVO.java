package cn.shu.zhulang.modules.member.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class LeaderApplicationVO {
    private Long id;
    private MemberSummaryVO applicant;
    private String reason;
    private String status;
    private Long reviewedBy;
    private String reviewNote;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
