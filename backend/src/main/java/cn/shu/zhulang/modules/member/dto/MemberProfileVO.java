package cn.shu.zhulang.modules.member.dto;

import lombok.Data;

import java.util.List;

@Data
public class MemberProfileVO {
    private Long id;
    private String username;
    private String realName;
    private String nickname;
    private String gender;
    private String signature;
    private String studentId;
    private String phone;
    private String email;
    private String avatarUrl;
    private List<String> roles;
}
