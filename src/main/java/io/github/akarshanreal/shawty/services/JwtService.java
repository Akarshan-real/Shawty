package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.config.JwtProperties;
import io.github.akarshanreal.shawty.dtos.AuthResponse;
import io.github.akarshanreal.shawty.dtos.UserResponse;
import io.github.akarshanreal.shawty.enums.Role;
import io.github.akarshanreal.shawty.enums.TokenType;
import io.github.akarshanreal.shawty.logging.LogContext;
import io.github.akarshanreal.shawty.models.User;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class JwtService {

    public static final String ISSUER = "shawty";
    public static final String TOKEN_TYPE_CLAIM = "token_type";
    public static final String USERNAME_CLAIM = "username";
    public static final String EMAIL_CLAIM = "email";
    public static final String ROLE_CLAIM = "role";

    private final JwtEncoder jwtEncoder;
    private final NimbusJwtDecoder refreshTokenDecoder;

    private final Duration accessTokenExpiration;
    private final Duration refreshTokenExpiration;

    private final UserService userService;

    public JwtService(JwtEncoder jwtEncoder,
                      SecretKey jwtSecretKey,
                      JwtProperties properties,
                      UserService userService) {
        this.jwtEncoder = jwtEncoder;
        this.accessTokenExpiration = properties.accessTokenExpiration();
        this.refreshTokenExpiration = properties.refreshTokenExpiration();
        this.userService = userService;

        this.refreshTokenDecoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        this.refreshTokenDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(ISSUER),
                tokenTypeValidator(TokenType.REFRESH)));
    }

    public AuthResponse issueTokens(User user) {
        LogContext.setUserId(user.getId());
        return new AuthResponse(
                generateToken(user, TokenType.ACCESS, accessTokenExpiration),
                generateToken(user, TokenType.REFRESH, refreshTokenExpiration),
                "Bearer",
                accessTokenExpiration.toSeconds(),
                refreshTokenExpiration.toSeconds(),
                UserResponse.from(user)
        );
    }

    public Jwt decodeRefreshToken(String refreshToken) {
        return refreshTokenDecoder.decode(refreshToken);
    }

    public User resolveUser(Jwt jwt) {
        Long id = null;

        String subject = jwt.getSubject();

        if (subject != null) {
            try {
                id = Long.valueOf(subject);
            } catch (NumberFormatException ignored) {
                // fall back to the email / username claims
            }
        }

        User user = userService.resolveUser(
                id,
                jwt.getClaimAsString(EMAIL_CLAIM),
                jwt.getClaimAsString(USERNAME_CLAIM));
        LogContext.setUserId(user.getId());
        return user;
    }

    private String generateToken(User user, TokenType tokenType, Duration expiration) {
        Instant now = Instant.now();
        Role role = user.getRole() == null ? Role.USER : user.getRole();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .issuedAt(now)
                .expiresAt(now.plus(expiration))
                .subject(String.valueOf(user.getId()))
                .id(UUID.randomUUID().toString())
                .claim(TOKEN_TYPE_CLAIM, tokenType.getValue())
                .claim(USERNAME_CLAIM, user.getUsername())
                .claim(EMAIL_CLAIM, user.getEmail())
                .claim(ROLE_CLAIM, role.name())
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public static OAuth2TokenValidator<Jwt> tokenTypeValidator(TokenType expectedType) {
        return jwt -> expectedType.getValue().equals(jwt.getClaimAsString(TOKEN_TYPE_CLAIM))
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "Invalid token type.", null));
    }
}
