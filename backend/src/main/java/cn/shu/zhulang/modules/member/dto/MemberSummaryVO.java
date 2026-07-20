package cn.shu.zhulang.modules.member.dto;

import lombok.Data;

import java.util.List;

@Data
public class MemberSummaryVO {
    private Long id;
    private String realName;
    private String nickname;
    private String gender;
    private String signature;
    private String avatarUrl;
    private List<String> roles;
}
