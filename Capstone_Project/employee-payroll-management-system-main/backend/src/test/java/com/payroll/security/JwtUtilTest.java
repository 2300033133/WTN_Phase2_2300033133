package com.payroll.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import javax.crypto.SecretKey;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilTest {

    private static final String TEST_SECRET =
            "jwt-unit-test-secret-only-long-enough-for-hmac-signing-2026";
    private static final String OTHER_TEST_SECRET =
            "different-jwt-test-secret-also-long-enough-for-hmac-signing";
    private static final long ACCESS_EXPIRATION_MS = 3_600_000L;
    private static final long REFRESH_EXPIRATION_MS = 7_200_000L;

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() throws Exception {
        jwtUtil = new JwtUtil();
        inject(jwtUtil, "jwtSecret", TEST_SECRET);
        inject(jwtUtil, "accessTokenExpirationMs", ACCESS_EXPIRATION_MS);
        inject(jwtUtil, "refreshTokenExpirationMs", REFRESH_EXPIRATION_MS);
    }

    @Test
    void accessTokenContainsUsernameUserIdAndAccessType() {
        String token = jwtUtil.generateAccessToken(userDetails("payroll-user"), 42L, "ADMIN");

        Claims claims = parseClaims(token, TEST_SECRET);

        assertEquals("payroll-user", claims.getSubject());
        assertEquals(42L, jwtUtil.extractUserId(token));
        assertEquals("ACCESS", jwtUtil.extractTokenType(token));
        assertEquals("ADMIN", claims.get("role", String.class));
    }

    @Test
    void refreshTokenContainsUsernameUserIdAndRefreshType() {
        String token = jwtUtil.generateRefreshToken(userDetails("payroll-user"), 84L);

        Claims claims = parseClaims(token, TEST_SECRET);

        assertEquals("payroll-user", claims.getSubject());
        assertEquals(84L, jwtUtil.extractUserId(token));
        assertEquals("REFRESH", jwtUtil.extractTokenType(token));
    }

    @Test
    void acceptsValidAccessToken() {
        String token = jwtUtil.generateAccessToken(userDetails("payroll-user"), 42L, "ADMIN");

        assertTrue(jwtUtil.isTokenValid(token, userDetails("payroll-user")));
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        inject(jwtUtil, "accessTokenExpirationMs", -1_000L);
        String expiredToken = jwtUtil.generateAccessToken(userDetails("payroll-user"), 42L, "ADMIN");

        assertFalse(jwtUtil.isTokenValid(expiredToken, userDetails("payroll-user")));
    }

    @Test
    void rejectsTokenSignedWithDifferentSecret() throws Exception {
        JwtUtil otherJwtUtil = new JwtUtil();
        inject(otherJwtUtil, "jwtSecret", OTHER_TEST_SECRET);
        inject(otherJwtUtil, "accessTokenExpirationMs", ACCESS_EXPIRATION_MS);
        inject(otherJwtUtil, "refreshTokenExpirationMs", REFRESH_EXPIRATION_MS);
        String token = otherJwtUtil.generateAccessToken(userDetails("payroll-user"), 42L, "ADMIN");

        assertFalse(jwtUtil.isTokenValid(token, userDetails("payroll-user")));
    }

    @Test
    void rejectsTokenForDifferentUsername() {
        String token = jwtUtil.generateAccessToken(userDetails("another-user"), 42L, "ADMIN");

        assertFalse(jwtUtil.isTokenValid(token, userDetails("payroll-user")));
    }

    @Test
    void rejectsMalformedTokenWithoutThrowing() {
        assertFalse(assertDoesNotThrow(
                () -> jwtUtil.isTokenValid("not-a-valid-jwt", userDetails("payroll-user"))));
    }

    private static UserDetails userDetails(String username) {
        return User.withUsername(username)
                .password("test-only-password")
                .authorities("ROLE_USER")
                .build();
    }

    private static Claims parseClaims(String token, String secret) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private static void inject(JwtUtil target, String fieldName, Object value) throws Exception {
        Field field = JwtUtil.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
