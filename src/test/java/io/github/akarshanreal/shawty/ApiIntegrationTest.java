package io.github.akarshanreal.shawty;

import io.github.akarshanreal.shawty.dtos.EmailIntelligenceResult;
import io.github.akarshanreal.shawty.enums.EmailReason;
import io.github.akarshanreal.shawty.models.Link;
import io.github.akarshanreal.shawty.repositories.LinkRepository;
import io.github.akarshanreal.shawty.repositories.UserRepository;
import io.github.akarshanreal.shawty.services.AbstractEmailIntelligenceService;
import io.github.akarshanreal.shawty.services.UrlValidator;
import io.github.akarshanreal.shawty.services.WorkerEmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class ApiIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private LinkRepository linkRepository;

    @MockitoBean
    private StringRedisTemplate stringRedisTemplate;

    @MockitoBean
    private UrlValidator urlValidator;

    @MockitoBean
    private WorkerEmailService workerEmailService;

    @MockitoBean
    private AbstractEmailIntelligenceService abstractEmailIntelligenceService;

    private MockMvc mockMvc;
    private final Map<String, String> redisStore = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        linkRepository.deleteAll();
        userRepository.deleteAll();
        redisStore.clear();

        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOps);
        lenient().when(stringRedisTemplate.execute(any(), anyList(), any())).thenReturn(List.of(1L, 60_000L));
        lenient().when(stringRedisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS)))
                .thenAnswer(inv -> redisStore.containsKey(inv.getArgument(0)) ? 30L : -2L);
        lenient().doAnswer(inv -> {
            redisStore.put(inv.getArgument(0), inv.getArgument(1));
            return null;
        }).when(valueOps).set(anyString(), anyString(), any(Duration.class));
        lenient().when(valueOps.get(anyString()))
                .thenAnswer(inv -> redisStore.get(inv.<String>getArgument(0)));
        lenient().when(valueOps.increment(anyString())).thenAnswer(inv -> {
            String key = inv.getArgument(0);
            long next = Long.parseLong(redisStore.getOrDefault(key, "0")) + 1L;
            redisStore.put(key, String.valueOf(next));
            return next;
        });
        lenient().when(stringRedisTemplate.delete(anyString()))
                .thenAnswer(inv -> redisStore.remove(inv.<String>getArgument(0)) != null);
        lenient().when(stringRedisTemplate.delete(anyCollection())).thenAnswer(inv -> {
            Collection<String> keys = inv.getArgument(0);
            long count = 0;
            for (String k : keys) {
                if (redisStore.remove(k) != null) {
                    count++;
                }
            }
            return count;
        });

        lenient().when(workerEmailService.isConfigured()).thenReturn(true);
        lenient().when(workerEmailService.sendOtp(anyString(), anyString(), any(), anyString(), anyInt()))
                .thenReturn(true);
    }

    @Test
    void authRolesAndAdminLogsAreEnforcedEndToEnd() throws Exception {
        MvcResult adminReg = mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"adminuser","email":"admin@example.com","password":"password123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andReturn();

        MvcResult userReg = mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"normaluser","email":"user@example.com","password":"password123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andReturn();

        JsonNode adminJson = objectMapper.readTree(adminReg.getResponse().getContentAsString());
        JsonNode userJson = objectMapper.readTree(userReg.getResponse().getContentAsString());
        String adminToken = adminJson.get("accessToken").asString();
        String userToken = userJson.get("accessToken").asString();
        String userRefresh = userJson.get("refreshToken").asString();
        long adminId = adminJson.get("user").get("id").asLong();

        // Self-only profile check
        mockMvc.perform(get("/api/users/" + adminId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // Refresh endpoint accepts refresh token and rejects access token
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + userRefresh + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + userToken + "\"}"))
                .andExpect(status().isUnauthorized());

        // Admin logs RBAC
        mockMvc.perform(get("/api/admin/logs")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/logs")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/logs")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("shawty.log"));

        mockMvc.perform(get("/api/admin/logs/nope.log")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Log file not found."));
    }

    @Test
    void shortenRedirectAndRateLimitHeadersWorkEndToEnd() throws Exception {
        when(urlValidator.normalizeAndValidate("https://example.com"))
                .thenReturn(CompletableFuture.completedFuture("https://example.com/"));

        MvcResult asyncResult = mockMvc.perform(post("/api/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\":\"https://example.com\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();

        MvcResult created = mockMvc.perform(asyncDispatch(asyncResult))
                .andExpect(status().isCreated())
                .andExpect(header().exists("X-RateLimit-Limit"))
                .andExpect(jsonPath("$.longUrl").value("https://example.com/"))
                .andReturn();

        String shortCode = objectMapper.readTree(created.getResponse().getContentAsString())
                .get("shortCode").asString();

        mockMvc.perform(get("/" + shortCode))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/"));

        // Expired link returns 410 Gone (clear simulated Redis cache after direct DB update)
        Link link = linkRepository.findByShortUrl(shortCode).orElseThrow();
        link.setExpiresAt(Instant.now().minus(Duration.ofMinutes(5)));
        linkRepository.save(link);
        redisStore.clear();

        mockMvc.perform(get("/" + shortCode))
                .andExpect(status().isGone());

        // Simulated rate limit exceeded returns 429 + Retry-After
        when(stringRedisTemplate.execute(any(), anyList(), any())).thenReturn(List.of(999L, 30_000L));
        mockMvc.perform(get("/" + shortCode))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "30"))
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    void openApiAndReadOnlySwaggerEndpointsArePublic() throws Exception {
        mockMvc.perform(get("/v3/api-docs/swagger-config"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("application/json")));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk());
    }

    @Test
    void profileAvatarPasswordAndDeleteLinkWorkEndToEnd() throws Exception {
        MvcResult firstReg = mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"pirate1","email":"pirate1@example.com","password":"password123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.pfp").value("luffy"))
                .andReturn();

        MvcResult secondReg = mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"pirate2","email":"pirate2@example.com","password":"password123"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String firstToken = objectMapper.readTree(firstReg.getResponse().getContentAsString())
                .get("accessToken").asString();
        String secondToken = objectMapper.readTree(secondReg.getResponse().getContentAsString())
                .get("accessToken").asString();

        mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + firstToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pfp").value("luffy"));

        MvcResult updated = mockMvc.perform(patch("/api/me")
                        .header("Authorization", "Bearer " + firstToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"captain1","pfp":"zoro"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("captain1"))
                .andExpect(jsonPath("$.user.pfp").value("zoro"))
                .andReturn();

        String updatedToken = objectMapper.readTree(updated.getResponse().getContentAsString())
                .get("accessToken").asString();

        mockMvc.perform(patch("/api/me")
                        .header("Authorization", "Bearer " + updatedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pfp\":\"unknown_hero\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/me/password")
                        .header("Authorization", "Bearer " + updatedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrongpw\",\"newPassword\":\"newpass1\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/me/password")
                        .header("Authorization", "Bearer " + updatedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"password123\",\"newPassword\":\"newpass1\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usernameOrEmail\":\"captain1\",\"password\":\"newpass1\"}"))
                .andExpect(status().isOk());

        when(urlValidator.normalizeAndValidate("https://example.org"))
                .thenReturn(CompletableFuture.completedFuture("https://example.org/"));

        MvcResult asyncLink = mockMvc.perform(post("/api/me/links")
                        .header("Authorization", "Bearer " + updatedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\":\"https://example.org\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();

        MvcResult linkRes = mockMvc.perform(asyncDispatch(asyncLink))
                .andExpect(status().isCreated())
                .andReturn();

        String shortCode = objectMapper.readTree(linkRes.getResponse().getContentAsString())
                .get("shortCode").asString();

        mockMvc.perform(delete("/api/me/links/" + shortCode)
                        .header("Authorization", "Bearer " + secondToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/me/links/" + shortCode)
                        .header("Authorization", "Bearer " + updatedToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/me/links/" + shortCode)
                        .header("Authorization", "Bearer " + updatedToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void forgotPasswordResetAndAccountDeletionOtpFlowsWorkEndToEnd() throws Exception {
        MvcResult reg = mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"otptest","email":"otptest@example.com","password":"oldpass1"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String accessToken = objectMapper.readTree(reg.getResponse().getContentAsString())
                .get("accessToken").asString();

        when(urlValidator.normalizeAndValidate("https://keep-anon.example"))
                .thenReturn(CompletableFuture.completedFuture("https://keep-anon.example/"));

        MvcResult asyncLink = mockMvc.perform(post("/api/me/links")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\":\"https://keep-anon.example\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();

        MvcResult linkRes = mockMvc.perform(asyncDispatch(asyncLink))
                .andExpect(status().isCreated())
                .andReturn();
        String shortCode = objectMapper.readTree(linkRes.getResponse().getContentAsString())
                .get("shortCode").asString();

        // Unknown email still returns 202 (anti-enumeration)
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@example.com\"}"))
                .andExpect(status().isAccepted());

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"otptest@example.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.expiresInSeconds").value(600));

        ArgumentCaptor<String> resetOtpCaptor = ArgumentCaptor.forClass(String.class);
        verify(workerEmailService, atLeastOnce()).sendOtp(
                eq("otptest@example.com"), eq("otptest"),
                eq(EmailReason.PASSWORD_RESET_OTP), resetOtpCaptor.capture(), eq(10));
        String resetOtp = resetOtpCaptor.getValue();

        mockMvc.perform(post("/api/auth/verify-reset-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"otptest@example.com\",\"otp\":\"000000\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/verify-reset-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"otptest@example.com\",\"otp\":\"" + resetOtp + "\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"otptest@example.com\",\"otp\":\"" + resetOtp + "\",\"newPassword\":\"newpass2\"}"))
                .andExpect(status().isNoContent());

        MvcResult loginAfterReset = mockMvc.perform(post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usernameOrEmail\":\"otptest\",\"password\":\"newpass2\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String freshToken = objectMapper.readTree(loginAfterReset.getResponse().getContentAsString())
                .get("accessToken").asString();

        mockMvc.perform(post("/api/me/delete-otp")
                        .header("Authorization", "Bearer " + freshToken))
                .andExpect(status().isAccepted());

        ArgumentCaptor<String> deleteOtpCaptor = ArgumentCaptor.forClass(String.class);
        verify(workerEmailService).sendOtp(
                eq("otptest@example.com"), eq("otptest"),
                eq(EmailReason.DELETE_ACCOUNT_OTP), deleteOtpCaptor.capture(), eq(10));
        String deleteOtp = deleteOtpCaptor.getValue();

        mockMvc.perform(delete("/api/me")
                        .header("Authorization", "Bearer " + freshToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"otp\":\"" + deleteOtp + "\"}"))
                .andExpect(status().isNoContent());

        assertTrue(userRepository.findByEmail("otptest@example.com").isEmpty());
        Link keptAnonLink = linkRepository.findByShortUrl(shortCode).orElseThrow();
        assertNull(keptAnonLink.getUser());
        assertTrue(redisStore.keySet().stream().noneMatch(key -> key.startsWith("link:code:") || key.startsWith("link:long:")));
    }

    @Test
    void adminEmailIntelligenceRequiresAdminAndReturnsResult() throws Exception {
        mockMvc.perform(head("/api/health")).andExpect(status().isOk());
        mockMvc.perform(head("/actuator/health")).andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/email-intelligence").param("email", "press@figma.com"))
                .andExpect(status().isUnauthorized());

        String userToken = registerAndGetAccessToken("regularuser", "regular@example.com", "secret123");
        mockMvc.perform(get("/api/admin/email-intelligence")
                        .param("email", "press@figma.com")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        String adminToken = registerAndGetAccessToken("adminuser", "admin@example.com", "secret123");
        when(abstractEmailIntelligenceService.inspect("press@figma.com"))
                .thenReturn(new EmailIntelligenceResult(
                        "press@figma.com",
                        "deliverable",
                        "valid_email",
                        true,
                        true,
                        true,
                        0.95,
                        false,
                        false,
                        true,
                        false,
                        "low",
                        "low",
                        "Figma",
                        "figma.com"
                ));

        mockMvc.perform(get("/api/admin/email-intelligence")
                        .param("email", "press@figma.com")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("press@figma.com"))
                .andExpect(jsonPath("$.deliverabilityStatus").value("deliverable"))
                .andExpect(jsonPath("$.organizationName").value("Figma"))
                .andExpect(jsonPath("$.domain").value("figma.com"));
    }

    private String registerAndGetAccessToken(String username, String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("accessToken").asString();
    }
}
