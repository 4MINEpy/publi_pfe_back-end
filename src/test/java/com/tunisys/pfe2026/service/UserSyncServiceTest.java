package com.tunisys.pfe2026.service;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.entity.UserRole;
import com.tunisys.pfe2026.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
public class UserSyncServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserSyncService userSyncService;

    @Test
    void shouldCreateUserIfNotExists() {
        String username = "mike";

        when(userRepository.findByUsername(username))
                .thenReturn(null);

        userSyncService.syncUser(username, Set.of(UserRole.ENGINEER));

        verify(userRepository).save(argThat(user ->
                user.getUsername().equals(username)
                        && user.getRoles().contains(UserRole.ENGINEER)
                        && user.getLastSyncedAt() != null
        ));
    }

    @Test
    void shouldUpdateExistingUserTimestamp() {
        String username = "mike";

        User existingUser = User.builder()
                .id(1L)
                .username(username)
                .roles(Set.of(UserRole.ENGINEER))
                .lastSyncedAt(null)
                .build();

        when(userRepository.findByUsername(username))
                .thenReturn(existingUser);

                userSyncService.syncUser(username, Set.of(UserRole.ADMIN, UserRole.ENGINEER));

        assertNotNull(existingUser.getLastSyncedAt());
                org.junit.jupiter.api.Assertions.assertEquals(Set.of(UserRole.ADMIN, UserRole.ENGINEER), existingUser.getRoles());
        verify(userRepository).save(existingUser);
    }

    @Test
    void shouldThrowExceptionWhenUsernameNull() {

        assertThrows(Exception.class, () ->
                                userSyncService.syncUser(null, Set.of(UserRole.ENGINEER))
        );
    }

        @Test
        void shouldThrowExceptionWhenRolesNull() {
                assertThrows(Exception.class, () ->
                                userSyncService.syncUser("mike", null)
                );
        }

        @Test
        void shouldThrowExceptionWhenRolesEmpty() {
                assertThrows(Exception.class, () ->
                                userSyncService.syncUser("mike", Set.of())
                );
        }

}
