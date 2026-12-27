package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.cache.LinkCacheService;
import io.github.akarshanreal.shawty.enums.OtpPurpose;
import io.github.akarshanreal.shawty.enums.Pfp;
import io.github.akarshanreal.shawty.enums.Role;
import io.github.akarshanreal.shawty.exceptions.InvalidCredentialsException;
import io.github.akarshanreal.shawty.exceptions.InvalidRequestException;
import io.github.akarshanreal.shawty.exceptions.UserAlreadyExistsException;
import io.github.akarshanreal.shawty.models.Link;
import io.github.akarshanreal.shawty.models.User;
import io.github.akarshanreal.shawty.repositories.LinkRepository;
import io.github.akarshanreal.shawty.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private LinkRepository linkRepository;
    @Mock
    private LinkCacheService linkCacheService;
    @Mock
    private WorkerEmailService workerEmailService;
    @Mock
    private OtpService otpService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, linkRepository, linkCacheService,
                passwordEncoder, workerEmailService, otpService,
                "Admin@Example.com, second@example.com");
    }

    @Test
    void registerNormalizesInputsAssignsAdminWhenConfiguredAndHashesPassword() {
        when(userRepository.existsByUsername("akarshan")).thenReturn(false);
        when(userRepository.existsByEmail("admin@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        User saved = userService.register("  akarshan  ", "  ADMIN@Example.com ", "secret12");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals("akarshan", captor.getValue().getUsername());
        assertEquals("admin@example.com", captor.getValue().getEmail());
        assertEquals(Role.ADMIN, captor.getValue().getRole());
        assertEquals(Pfp.LUFFY, captor.getValue().getPfp());
        assertNotEquals("secret12", captor.getValue().getPassword());
        assertEquals(1L, saved.getId());
        verify(workerEmailService).sendWelcomeEmail(saved);
    }

    @Test
    void registerAssignsUserRoleForNonAdminEmailAndRejectsDuplicates() {
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User saved = userService.register("alice", "alice@example.com", "secret12");
        assertEquals(Role.USER, saved.getRole());

        when(userRepository.existsByUsername("taken")).thenReturn(true);
        assertThrows(UserAlreadyExistsException.class,
                () -> userService.register("taken", "new@example.com", "secret12"));
    }

    @Test
    void authenticateSupportsEmailFallbackAndRejectsWrongPassword() {
        User user = User.builder()
                .id(7L)
                .username("bob")
                .email("bob@example.com")
                .role(Role.USER)
                .password(passwordEncoder.encode("secret12"))
                .build();

        when(userRepository.findByUsername("BOB@EXAMPLE.COM")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("bob@example.com")).thenReturn(Optional.of(user));

        User authenticated = userService.authenticate(" BOB@EXAMPLE.COM ", "secret12");
        assertEquals(7L, authenticated.getId());

        assertThrows(InvalidCredentialsException.class,
                () -> userService.authenticate("bob@example.com", "wrongpass"));
    }

    @Test
    void resolveUserFallsBackFromIdToEmailToUsername() {
        User byUsername = User.builder().id(9L).username("carol").email("carol@example.com").role(Role.USER).build();
        when(userRepository.findById(99L)).thenReturn(Optional.empty());
        when(userRepository.findByEmail("carol@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByUsername("carol")).thenReturn(Optional.of(byUsername));

        User resolved = userService.resolveUser(99L, "CAROL@example.com", "carol");
        assertEquals(9L, resolved.getId());

        when(userRepository.findByUsername("missing")).thenReturn(Optional.empty());
        assertThrows(InvalidCredentialsException.class,
                () -> userService.resolveUser(99L, "carol@example.com", "missing"));
    }

    @Test
    void updateProfileAndChangePasswordEnforceUniquenessAndCurrentPassword() {
        User user = User.builder()
                .id(12L)
                .username("alice")
                .email("alice@example.com")
                .role(Role.USER)
                .pfp(Pfp.LUFFY)
                .password(passwordEncoder.encode("secret12"))
                .build();

        when(userRepository.existsByUsername("nami_sw")).thenReturn(false);
        when(userRepository.existsByEmail("nami@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User updated = userService.updateProfile(user, "  nami_sw ", " NAMI@Example.com ", Pfp.NAMI);
        assertEquals("nami_sw", updated.getUsername());
        assertEquals("nami@example.com", updated.getEmail());
        assertEquals(Pfp.NAMI, updated.getPfp());

        assertThrows(InvalidRequestException.class,
                () -> userService.updateProfile(user, "  abc  ", null, null));

        when(userRepository.existsByUsername("taken")).thenReturn(true);
        assertThrows(UserAlreadyExistsException.class,
                () -> userService.updateProfile(user, "taken", null, null));

        assertThrows(InvalidCredentialsException.class,
                () -> userService.changePassword(user, "wrongpw", "newpass1"));

        userService.changePassword(user, "secret12", "newpass1");
        assertEquals(true, passwordEncoder.matches("newpass1", user.getPassword()));
    }

    @Test
    void deleteAccountAnonymizesLinksEvictsCacheAndDeletesUser() {
        User user = User.builder().id(15L).username("brook").email("brook@example.com").build();
        Link link = Link.builder().id(50L).longUrl("https://example.com/a").shortUrl("Ab12").user(user).build();

        when(linkRepository.findByUserIdOrderByCreatedAtDesc(15L)).thenReturn(java.util.List.of(link));

        userService.deleteAccount(user, "123456");

        verify(otpService).verifyAndConsume(user, OtpPurpose.ACCOUNT_DELETE, "123456");
        verify(linkRepository).clearOwnerByUserId(15L);
        verify(userRepository).deleteById(15L);
        verify(linkCacheService).evict("https://example.com/a", "Ab12");
    }
}
