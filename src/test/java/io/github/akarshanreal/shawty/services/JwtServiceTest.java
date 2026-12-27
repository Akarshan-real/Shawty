package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.config.JwtProperties;
import io.github.akarshanreal.shawty.config.SecurityConfig;
import io.github.akarshanreal.shawty.dtos.AuthResponse;
import io.github.akarshanreal.shawty.enums.Role;
import io.github.akarshanreal.shawty.models.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtException;

import javax.crypto.SecretKey;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtServiceTest {

    @Mock
    private UserService userService;

    private JwtService jwtService;
    private JwtDecoder accessTokenDecoder;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties(
                "01234567890123456789012345678901",
                Duration.ofMinutes(5),
                Duration.ofDays(7));
        SecurityConfig securityConfig = new SecurityConfig();
        SecretKey secretKey = securityConfig.jwtSecretKey(properties);
        JwtEncoder encoder = securityConfig.jwtEncoder(secretKey);
        accessTokenDecoder = securityConfig.jwtDecoder(secretKey);
        jwtService = new JwtService(encoder, secretKey, properties, userService);
    }

    @Test
    void issueTokensSeparatesAccessAndRefreshTokenTypesAndIncludesRole() {
        User admin = User.builder()
                .id(42L)
                .username("akarshan")
                .email("akarshan@example.com")
                .role(Role.ADMIN)
                .build();

        AuthResponse tokens = jwtService.issueTokens(admin);

        assertEquals("Bearer", tokens.tokenType());
        assertEquals(300L, tokens.expiresIn());
        assertEquals(604800L, tokens.refreshExpiresIn());
        assertEquals(Role.ADMIN, tokens.user().role());

        Jwt accessJwt = accessTokenDecoder.decode(tokens.accessToken());
        assertEquals("42", accessJwt.getSubject());
        assertEquals("ADMIN", accessJwt.getClaimAsString(JwtService.ROLE_CLAIM));

        Jwt refreshJwt = jwtService.decodeRefreshToken(tokens.refreshToken());
        assertEquals("42", refreshJwt.getSubject());

        // Access tokens must be rejected by the refresh decoder, and vice versa.
        assertThrows(JwtException.class, () -> jwtService.decodeRefreshToken(tokens.accessToken()));
        assertThrows(JwtException.class, () -> accessTokenDecoder.decode(tokens.refreshToken()));

        when(userService.resolveUser(42L, "akarshan@example.com", "akarshan")).thenReturn(admin);
        User resolved = jwtService.resolveUser(refreshJwt);
        assertEquals(42L, resolved.getId());
    }
}
