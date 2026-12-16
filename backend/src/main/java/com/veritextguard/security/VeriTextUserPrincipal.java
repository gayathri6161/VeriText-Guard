package com.veritextguard.security;

import com.veritextguard.entity.AccountStatus;
import com.veritextguard.entity.RoleName;
import com.veritextguard.entity.UserEntity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Spring Security UserDetails backed by UserEntity without exposing password hashes to APIs.
 */
public class VeriTextUserPrincipal implements UserDetails {

    private final UUID userId;
    private final String email;
    private final String fullName;
    private final String passwordHash;
    private final RoleName roleName;
    private final AccountStatus accountStatus;
    private final Instant createdAt;

    public VeriTextUserPrincipal(UserEntity user) {
        this.userId = user.userId();
        this.email = user.email();
        this.fullName = user.fullName();
        this.passwordHash = user.passwordHash();
        this.roleName = user.roleName();
        this.accountStatus = user.accountStatus();
        this.createdAt = user.createdAt();
    }

    public UUID getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public RoleName getRoleName() {
        return roleName;
    }

    public AccountStatus getAccountStatus() {
        return accountStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(roleName.name()));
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
        return accountStatus != AccountStatus.REJECTED && accountStatus != AccountStatus.DEACTIVATED;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return accountStatus == AccountStatus.ACTIVE;
    }
}
