package com.medihome.security;

import com.medihome.entity.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class MediHomeUserDetails implements UserDetails {

    private final Long id;
    private final String name;
    private final String email;
    private final String password;
    private final String role;
    private final boolean verified;

    public MediHomeUserDetails(User user) {
        this.id = user.getId();
        this.name = user.getName();
        this.email = user.getEmail();
        this.password = user.getPassword();
        this.role = user.getRole() == null ? "customer" : user.getRole().toLowerCase();
        this.verified = user.isVerified();
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getRole() { return role; }
    public boolean isVerified() { return verified; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        String authority = "admin".equalsIgnoreCase(role) ? "ROLE_ADMIN" : "ROLE_CUSTOMER";
        return List.of(new SimpleGrantedAuthority(authority));
    }

    @Override
    public String getPassword() { return password; }

    @Override
    public String getUsername() { return email; }

    @Override
    public boolean isAccountNonExpired() { return true; }

    @Override
    public boolean isAccountNonLocked() { return true; }

    @Override
    public boolean isCredentialsNonExpired() { return true; }

    @Override
    public boolean isEnabled() { return verified; }
}
