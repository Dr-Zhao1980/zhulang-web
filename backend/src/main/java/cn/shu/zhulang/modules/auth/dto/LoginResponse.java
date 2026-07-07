package cn.shu.zhulang.modules.auth.dto;

import lombok.Data;

import java.util.List;

@Data
public class LoginResponse {
    private String token;
    private UserInfoVO user;
    private List<String> roles;
    private List<String> permissions;
}
