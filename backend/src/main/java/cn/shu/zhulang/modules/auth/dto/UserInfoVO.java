package cn.shu.zhulang.modules.auth.dto;

import lombok.Data;

import java.util.List;

@Data
public class UserInfoVO {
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
    private List<String> permissions;
}
