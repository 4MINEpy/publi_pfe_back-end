package com.tunisys.pfe2026.controller;

import com.tunisys.pfe2026.dto.JwtResponse;
import com.tunisys.pfe2026.dto.LoginRequest;
import com.tunisys.pfe2026.entity.UserRole;
import com.tunisys.pfe2026.security.JwtProvider;
import com.tunisys.pfe2026.service.UserSyncService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtProvider jwtProvider;
    private final LdapTemplate ldapTemplate;
    private final UserSyncService userSyncService;

    @PostMapping("/login")
    public JwtResponse login(@RequestBody LoginRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
            );

            // Query LDAP directly for group memberships
            String userDn = "cn=" + request.getUsername() + ",ou=users,ou=system";
            List<String> groups = ldapTemplate.search(
                    "ou=groups", "(uniqueMember=" + userDn + ")",
                    (org.springframework.ldap.core.AttributesMapper<String>) attrs -> (String) attrs.get("cn").get()
            );

            Set<UserRole> mappedRoles = mapLdapGroupsToRoles(groups);
            if (mappedRoles.isEmpty()) {
                throw new BadCredentialsException("No supported role found for the user");
            }

            userSyncService.syncUser(authentication.getName(), mappedRoles);

            List<String> jwtRoles = mappedRoles.stream()
                    .map(Enum::name)
                    .distinct()
                    .sorted()
                    .toList();

            String jwt = jwtProvider.generateToken(authentication.getName(), jwtRoles);

            return new JwtResponse(jwt, authentication.getName(), jwtRoles);

        } catch (AuthenticationException e) {
            throw new RuntimeException("Invalid username/password");
        }
    }

    private Set<UserRole> mapLdapGroupsToRoles(List<String> groups) {
        if (groups == null || groups.isEmpty()) {
            return Set.of();
        }

        Set<UserRole> roles = new HashSet<>();
        for (String group : groups) {
            if (group == null || group.isBlank()) {
                continue;
            }

            String normalized = group.trim().toUpperCase(Locale.ROOT);
            if (normalized.startsWith("ROLE_")) {
                normalized = normalized.substring("ROLE_".length());
            }

            try {
                roles.add(UserRole.valueOf(normalized));
            } catch (IllegalArgumentException ignored) {
                // Ignore unsupported LDAP groups to prevent unauthorized role elevation.
            }
        }

        return roles;
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        return ResponseEntity.ok("Logged out");
    }
}
