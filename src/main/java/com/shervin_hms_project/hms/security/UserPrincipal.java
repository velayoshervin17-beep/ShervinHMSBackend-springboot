package com.shervin_hms_project.hms.security;

import com.shervin_hms_project.hms.entity.User;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

@Getter
public class UserPrincipal implements UserDetails {

    private final Long id;
    private final String email;
    private final String passwordHash;
    private final boolean active;
    private final boolean mustChangePassword;
    private final Long roleId;
    private final String roleName;
    private final Collection<? extends GrantedAuthority> authorities;

    public UserPrincipal(Long id, String email, String passwordHash, boolean active, boolean mustChangePassword,
                         Long roleId, String roleName,
                         Collection<? extends GrantedAuthority> authorities) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.active = active;
        this.mustChangePassword = mustChangePassword;
        this.roleId = roleId;
        this.roleName = roleName;
        this.authorities = authorities;
    }

    public static UserPrincipal fromUser(User user) {
        String roleName = user.getRole() != null ? user.getRole().getName() : null;
        Long roleId = user.getRole() != null ? user.getRole().getId() : null;
        List<SimpleGrantedAuthority> authorities = roleName == null
                ? List.of()
                : List.of(new SimpleGrantedAuthority("ROLE_" + roleName.toUpperCase().replace(' ', '_')));

        return new UserPrincipal(
                user.getId(),
                user.getEmail(),
                user.getPasswordHash(),
                Boolean.TRUE.equals(user.getIsActive()),
                Boolean.TRUE.equals(user.getMustChangePassword()),
                roleId,
                roleName,
                authorities
        );
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return active;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }
}
