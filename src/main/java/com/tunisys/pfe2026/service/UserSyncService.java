package com.tunisys.pfe2026.service;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.entity.UserRole;
import com.tunisys.pfe2026.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserSyncService {

    private final UserRepository userRepository;

    public void syncUser(String username, Set<UserRole> roles) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username cannot be null or empty");
        }
        if (roles == null || roles.isEmpty()) {
            throw new IllegalArgumentException("Roles cannot be null or empty");
        }

        Set<UserRole> normalizedRoles = new HashSet<>(roles);
        Instant now = Instant.now();
        User user = userRepository.findByUsername(username);
        if (user == null) {
            user = User.builder()
                    .username(username)
                    .roles(normalizedRoles)
                    .lastSyncedAt(now)
                    .build();
        } else {
            user.setRoles(normalizedRoles);
            user.setLastSyncedAt(now);
        }
        userRepository.save(user);
    }
}
