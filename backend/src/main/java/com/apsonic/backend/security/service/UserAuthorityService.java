package com.apsonic.backend.security.service;

import com.apsonic.backend.modules.auth.entity.User;
import com.apsonic.backend.modules.auth.repository.UserRepository;
import com.apsonic.backend.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * Caches a user's role + permission names so the JWT filter (every authenticated request) does not have to
 * re-walk the {@code User.roles} / {@code Role.permissions} join chain on every single call. See
 * {@link com.apsonic.backend.config.CacheConfig#USER_AUTHORITIES}.
 */
@Service
@RequiredArgsConstructor
public class UserAuthorityService {

    private final UserRepository userRepository;

    @Cacheable(value = "userAuthorities", key = "#userId")
    @Transactional(readOnly = true)
    public Set<String> getAuthorityNames(Long userId) {
        return userRepository.findById(userId)
                .map(UserPrincipal::authorityNamesOf)
                .orElseGet(Set::of);
    }
}
