package com.tunisys.pfe2026.security;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Field;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class JwtProviderTest {

    private JwtProvider jwtProvider;

    @BeforeEach
    void setUp() throws Exception {
        jwtProvider = new JwtProvider();
        // Inject values via reflection since @Value won't run in unit tests
        setField(jwtProvider, "SECRET_KEY", "MySuperSecretKeyThatIsAtLeast32BytesLong!!");
        setField(jwtProvider, "EXPIRATION", 3600000L); // 1 hour
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    // ─── generateToken ───────────────────────────────────────────

    @Test
    void generateToken_shouldReturnNonNullToken() {
        String token = jwtProvider.generateToken("user1", List.of("ENGINEER"));

        assertNotNull(token);
        assertFalse(token.isEmpty());
    }

    @Test
    void generateToken_shouldContainThreeParts() {
        String token = jwtProvider.generateToken("user1", List.of("ENGINEER"));

        // JWT format: header.payload.signature
        String[] parts = token.split("\\.");
        assertEquals(3, parts.length);
    }

    // ─── validateToken ───────────────────────────────────────────

    @Test
    void validateToken_validToken_shouldReturnTrue() {
        String token = jwtProvider.generateToken("user1", List.of("ENGINEER"));

        assertTrue(jwtProvider.validateToken(token));
    }

    @Test
    void validateToken_invalidToken_shouldReturnFalse() {
        assertFalse(jwtProvider.validateToken("invalid.token.here"));
    }

    @Test
    void validateToken_tamperedToken_shouldReturnFalse() {
        String token = jwtProvider.generateToken("user1", List.of("ENGINEER"));
        String tampered = token.substring(0, token.length() - 5) + "XXXXX";

        assertFalse(jwtProvider.validateToken(tampered));
    }

    @Test
    void validateToken_expiredToken_shouldReturnFalse() throws Exception {
        // Create a provider with 0ms expiration
        JwtProvider shortLivedProvider = new JwtProvider();
        setField(shortLivedProvider, "SECRET_KEY", "MySuperSecretKeyThatIsAtLeast32BytesLong!!");
        setField(shortLivedProvider, "EXPIRATION", 0L);

        String token = shortLivedProvider.generateToken("user1", List.of("ENGINEER"));
        // Token is already expired
        Thread.sleep(10);

        assertFalse(shortLivedProvider.validateToken(token));
    }

    // ─── getUsernameFromToken ────────────────────────────────────

    @Test
    void getUsernameFromToken_shouldReturnCorrectUsername() {
        String token = jwtProvider.generateToken("engineer1", List.of("ENGINEER"));

        String username = jwtProvider.getUsernameFromToken(token);

        assertEquals("engineer1", username);
    }

    // ─── getRolesFromToken ───────────────────────────────────────

    @Test
    void getRolesFromToken_shouldReturnCorrectRoles() {
        List<String> roles = List.of("ENGINEER", "ADMIN");
        String token = jwtProvider.generateToken("user1", roles);

        List<String> extractedRoles = jwtProvider.getRolesFromToken(token);

        assertEquals(2, extractedRoles.size());
        assertTrue(extractedRoles.contains("ENGINEER"));
        assertTrue(extractedRoles.contains("ADMIN"));
    }

    @Test
    void getRolesFromToken_singleRole_shouldWork() {
        String token = jwtProvider.generateToken("user1", List.of("ENGINEER"));

        List<String> extractedRoles = jwtProvider.getRolesFromToken(token);

        assertEquals(1, extractedRoles.size());
        assertEquals("ENGINEER", extractedRoles.get(0));
    }

    // ─── roundtrip ───────────────────────────────────────────────

    @Test
    void fullRoundtrip_shouldPreserveAllClaims() {
        String username = "testUser";
        List<String> roles = List.of("ENGINEER", "REVIEWER");

        String token = jwtProvider.generateToken(username, roles);

        assertTrue(jwtProvider.validateToken(token));
        assertEquals(username, jwtProvider.getUsernameFromToken(token));
        assertEquals(roles, jwtProvider.getRolesFromToken(token));
    }
}
