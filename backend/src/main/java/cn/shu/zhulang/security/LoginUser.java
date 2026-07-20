package cn.shu.zhulang.security;

import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Getter
public class LoginUser implements UserDetails {

    private final Long userId;
    private final String username;
    private final String password;
    private final String realName;
    private final String nickname;
    private final String gender;
    private final String signature;
    private final String studentId;
    private final String phone;
    private final String email;
    private final String avatarUrl;
    private final boolean enabled;
    private final List<String> roles;
    private final Set<String> permissions;

    public LoginUser(Long userId, String username, String password, String realName,
                     boolean enabled, List<String> roles, Set<String> permissions) {
        this(userId, username, password, realName, null, null, null,
                null, null, null, null, enabled, roles, permissions);
    }

    public LoginUser(Long userId, String username, String password, String realName,
                     String nickname, String gender, String signature, String studentId,
                     String phone, String email, String avatarUrl,
                     boolean enabled, List<String> roles, Set<String> permissions) {
        this.userId = userId;
        this.username = username;
        this.password = password;
        this.realName = realName;
        this.nickname = nickname;
        this.gender = gender;
        this.signature = signature;
        this.studentId = studentId;
        this.phone = phone;
        this.email = email;
        this.avatarUrl = avatarUrl;
        this.enabled = enabled;
        this.roles = roles;
        this.permissions = permissions;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        Stream<SimpleGrantedAuthority> roleAuthorities = roles.stream()
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r));
        Stream<SimpleGrantedAuthority> permAuthorities = permissions.stream()
                .map(SimpleGrantedAuthority::new);
        return Stream.concat(roleAuthorities, permAuthorities).collect(Collectors.toList());
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
