package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.cache.LinkCacheService;
import io.github.akarshanreal.shawty.enums.NormalizeType;
import io.github.akarshanreal.shawty.enums.OtpPurpose;
import io.github.akarshanreal.shawty.enums.Pfp;
import io.github.akarshanreal.shawty.enums.Role;
import io.github.akarshanreal.shawty.exceptions.InvalidCredentialsException;
import io.github.akarshanreal.shawty.exceptions.InvalidRequestException;
import io.github.akarshanreal.shawty.exceptions.UserAlreadyExistsException;
import io.github.akarshanreal.shawty.logging.LogContext;
import io.github.akarshanreal.shawty.models.Link;
import io.github.akarshanreal.shawty.models.User;
import io.github.akarshanreal.shawty.repositories.LinkRepository;
import io.github.akarshanreal.shawty.repositories.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class UserService {

    private final UserRepository userRepository;
    private final LinkRepository linkRepository;
    private final LinkCacheService linkCacheService;
    private final PasswordEncoder passwordEncoder;
    private final WorkerEmailService workerEmailService;
    private final OtpService otpService;
    private final Set<String> adminEmails;

    public UserService(UserRepository userRepository,
                       LinkRepository linkRepository,
                       LinkCacheService linkCacheService,
                       PasswordEncoder passwordEncoder,
                       WorkerEmailService workerEmailService,
                       OtpService otpService,
                       @Value("${app.security.admin-emails:}") String adminEmails) {
        this.userRepository = userRepository;
        this.linkRepository = linkRepository;
        this.linkCacheService = linkCacheService;
        this.passwordEncoder = passwordEncoder;
        this.workerEmailService = workerEmailService;
        this.otpService = otpService;
        this.adminEmails = parseAdminEmails(adminEmails);
    }

    @Transactional
    public User register(String username, String email, String rawPassword) {
        String normalizedUsername = normalize(username, NormalizeType.USERNAME);
        String normalizedEmail = normalize(email, NormalizeType.EMAIL);

        if (userRepository.existsByUsername(normalizedUsername)) {
            throw new UserAlreadyExistsException("Username is already taken.");
        }
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new UserAlreadyExistsException("Email is already registered.");
        }

        Role role = adminEmails.contains(normalizedEmail) ? Role.ADMIN : Role.USER;

        User user = User.builder()
                .username(normalizedUsername)
                .email(normalizedEmail)
                .role(role)
                .pfp(Pfp.DEFAULT)
                .password(passwordEncoder.encode(rawPassword))
                .build();

        User saved = userRepository.save(user);
        LogContext.setUserId(saved.getId());
        log.info("event=user_registered userId={} role={}", saved.getId(), saved.getRole());
        workerEmailService.sendWelcomeEmail(saved);
        return saved;
    }

    @Transactional(readOnly = true)
    public User authenticate(String usernameOrEmail, String rawPassword) {
        String identifier = usernameOrEmail == null ? "" : usernameOrEmail.trim();

        User user = userRepository.findByUsername(normalize(identifier, NormalizeType.USERNAME))
                .or(() -> userRepository.findByEmail(normalize(identifier, NormalizeType.EMAIL)))
                .orElseThrow(() -> {
                    log.warn("event=login_failed");
                    return new InvalidCredentialsException("Invalid username/email or password.");
                });

        if (rawPassword == null || !passwordEncoder.matches(rawPassword, user.getPassword())) {
            log.warn("event=login_failed userId={}", user.getId());
            throw new InvalidCredentialsException("Invalid username/email or password.");
        }

        LogContext.setUserId(user.getId());
        log.info("event=login_succeeded userId={} role={}", user.getId(), user.getRole());
        return user;
    }

    @Transactional
    public User updateProfile(User user, String username, String email, Pfp pfp) {
        boolean changed = false;

        if (username != null) {
            String normalizedUsername = normalize(username, NormalizeType.USERNAME);
            if (normalizedUsername.length() < 4 || normalizedUsername.length() > 64) {
                throw new InvalidRequestException("Username must be between 4 and 64 characters.");
            }
            if (!normalizedUsername.equals(user.getUsername())) {
                if (userRepository.existsByUsername(normalizedUsername)) {
                    throw new UserAlreadyExistsException("Username is already taken.");
                }
                user.setUsername(normalizedUsername);
                changed = true;
            }
        }

        if (email != null) {
            String normalizedEmail = normalize(email, NormalizeType.EMAIL);
            if (normalizedEmail.isEmpty() || normalizedEmail.length() > 255) {
                throw new InvalidRequestException("Email must not be blank.");
            }
            if (!normalizedEmail.equals(user.getEmail())) {
                if (userRepository.existsByEmail(normalizedEmail)) {
                    throw new UserAlreadyExistsException("Email is already registered.");
                }
                user.setEmail(normalizedEmail);
                changed = true;
            }
        }

        if (pfp != null && pfp != user.getPfp()) {
            user.setPfp(pfp);
            changed = true;
        }

        if (!changed) {
            return user;
        }

        User saved = userRepository.save(user);
        LogContext.setUserId(saved.getId());
        log.info("event=profile_updated userId={} pfp={}", saved.getId(), saved.getPfp());
        return saved;
    }

    @Transactional
    public void changePassword(User user, String currentPassword, String newPassword) {
        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new InvalidCredentialsException("Current password is incorrect.");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        LogContext.setUserId(user.getId());
        log.info("event=password_changed userId={}", user.getId());
    }

    @Transactional(readOnly = true)
    public void requestPasswordResetOtp(String email) {
        String normalizedEmail = normalize(email, NormalizeType.EMAIL);
        if (normalizedEmail == null || normalizedEmail.isEmpty()) {
            return;
        }
        userRepository.findByEmail(normalizedEmail)
                .ifPresent(user -> otpService.requestOtp(user, OtpPurpose.PASSWORD_RESET));
    }

    @Transactional(readOnly = true)
    public void verifyPasswordResetOtp(String email, String otp) {
        String normalizedEmail = normalize(email, NormalizeType.EMAIL);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new InvalidRequestException("Invalid or expired verification code."));

        otpService.verify(user, OtpPurpose.PASSWORD_RESET, otp);
    }

    @Transactional
    public void resetPasswordWithOtp(String email, String otp, String newPassword) {
        String normalizedEmail = normalize(email, NormalizeType.EMAIL);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new InvalidRequestException("Invalid or expired verification code."));

        otpService.verifyAndConsume(user, OtpPurpose.PASSWORD_RESET, otp);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        LogContext.setUserId(user.getId());
        log.info("event=password_reset userId={}", user.getId());
    }

    @Transactional(readOnly = true)
    public void requestAccountDeleteOtp(User user) {
        otpService.requestOtp(user, OtpPurpose.ACCOUNT_DELETE);
    }

    @Transactional
    public void deleteAccount(User user, String otp) {
        otpService.verifyAndConsume(user, OtpPurpose.ACCOUNT_DELETE, otp);

        Long userId = user.getId();
        List<String[]> linkKeysToEvict = linkRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(link -> new String[]{link.getLongUrl(), link.getShortUrl()})
                .toList();

        linkRepository.clearOwnerByUserId(userId);
        userRepository.deleteById(userId);
        userRepository.flush();

        for (String[] pair : linkKeysToEvict) {
            linkCacheService.evict(pair[0], pair[1]);
        }

        LogContext.setUserId(userId);
        log.info("event=account_deleted userId={} anonymizedLinks={}", userId, linkKeysToEvict.size());
    }

    private static Set<String> parseAdminEmails(String raw) {
        if (raw == null || raw.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    @Transactional(readOnly = true)
    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<User> findByUsername(String username) {
        return userRepository.findByUsername(normalize(username, NormalizeType.USERNAME));
    }

    @Transactional(readOnly = true)
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(normalize(email, NormalizeType.EMAIL));
    }

    @Transactional(readOnly = true)
    public boolean existsByEmail(String email) {
        return userRepository.existsByEmail(normalize(email, NormalizeType.EMAIL));
    }

    /**
     * Finds a user from token claims, trying user id first, then email, then username.
     */
    @Transactional(readOnly = true)
    public User resolveUser(Long id, String email, String username) {
        if (id != null) {
            Optional<User> byId = userRepository.findById(id);
            if (byId.isPresent()) {
                return byId.get();
            }
        }
        if (email != null && !email.isBlank()) {
            Optional<User> byEmail = userRepository.findByEmail(normalize(email, NormalizeType.EMAIL));
            if (byEmail.isPresent()) {
                return byEmail.get();
            }
        }
        if (username != null && !username.isBlank()) {
            Optional<User> byUsername = userRepository.findByUsername(normalize(username, NormalizeType.USERNAME));
            if (byUsername.isPresent()) {
                return byUsername.get();
            }
        }
        throw new InvalidCredentialsException("User for this token no longer exists.");
    }

    private String normalize(String value, NormalizeType type) {
        if (value == null) {
            return null;
        }
        return switch (type) {
            case USERNAME -> value.trim();
            case EMAIL -> value.trim().toLowerCase(Locale.ROOT);
        };
    }
}
