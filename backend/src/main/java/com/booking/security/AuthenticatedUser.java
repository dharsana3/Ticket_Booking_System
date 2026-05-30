package com.booking.security;

import lombok.Getter;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collection;

@Getter
public class AuthenticatedUser {
    private final Long id;
    private final String username;
    private final Collection<SimpleGrantedAuthority> authorities;

    public AuthenticatedUser(Long id, String username, Collection<SimpleGrantedAuthority> authorities) {
        this.id = id;
        this.username = username;
        this.authorities = authorities;
    }
}
