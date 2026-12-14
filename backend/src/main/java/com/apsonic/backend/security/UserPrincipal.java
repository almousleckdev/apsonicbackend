package com.apsonic.backend.security;

import com.apsonic.backend.modules.auth.entity.User;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

@Getter
@Builder
@AllArgsConstructor
@EqualsAndHashCode(of = "id")
public class UserPrincipal implements UserDetails {

    private final Long id;
    private final String email;
    private final String username;
    @JsonIgnore
    private final String password;
    private final String firstName;
    private final String lastName;
    private final String avatarUrl;
    private final boolean enabled;
    private final boolean accountNonExpired;
    private final boolean credentialsNonExpired;
    private final boolean accountNonLocked;
    private final Collection<? extends GrantedAuthority> authorities;

    public static UserPrincipal create(User user) {
        return create(user, authorityNamesOf(user));
    }

    /** Builds the principal from role/permission names already resolved elsewhere (e.g. a cache), so the caller
     * controls whether {@code user.getRoles()} is walked at all. */
    public static UserPrincipal create(User user, Set<String> authorityNames) {
        Set<GrantedAuthority> authorities = authorityNames.stream()
                .map(name -> (GrantedAuthority) new SimpleGrantedAuthority(name))
                .collect(java.util.stream.Collectors.toCollection(HashSet::new));

        return UserPrincipal.builder()
                .id(user.getId())
                .email(user.getEmail())
                .username(user.getUsername())
                .password(user.getPassword())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .avatarUrl(user.getAvatarUrl())
                .enabled(user.isEnabled())
                .accountNonExpired(user.isAccountNonExpired())
                .credentialsNonExpired(user.isCredentialsNonExpired())
                .accountNonLocked(!com.apsonic.backend.modules.auth.service.LoginLockPolicy.isLocked(user, java.time.Instant.now()))
                .authorities(authorities)
                .build();
    }

    /** Role and permission names of a user, read from its (lazy) role/permission associations. */
    public static Set<String> authorityNamesOf(User user) {
        Set<String> names = new HashSet<>();
        if (user.getRoles() != null) {
            user.getRoles().forEach(role -> {
                if (role != null && role.getName() != null) {
                    names.add(role.getName());
                    if (role.getPermissions() != null) {
                        role.getPermissions().forEach(permission -> {
                            if (permission != null && permission.getName() != null) {
                                names.add(permission.getName());
                            }
                        });
                    }
                }
            });
        }
        return names;
    }
}
