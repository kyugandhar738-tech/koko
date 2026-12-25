package com.livemenu;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.livemenu.domain.PasswordResetToken;
import com.livemenu.repository.OwnerRepository;
import com.livemenu.repository.PasswordResetTokenRepository;
import com.livemenu.security.AuthRateLimiter;
import com.livemenu.service.PasswordResetService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PasswordResetIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthRateLimiter rateLimiter;

    @Autowired
    private OwnerRepository ownerRepository;

    @Autowired
    private PasswordResetTokenRepository tokenRepository;

    @MockitoBean
    private JavaMailSender mailSender;

    @BeforeEach
    void setup() {
        rateLimiter.reset();
        reset(mailSender);
    }

    private String registerAndGetToken(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "email", email,
                "password", "OriginalPass123!",
                "restaurantName", "Reset Diner",
                "inviteCode", "test-invite-code"
        ));
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    private String extractRawToken(SimpleMailMessage msg) {
        String text = msg.getText();
        assertThat(text).contains("http://localhost:5173/owner/reset-password?token=");
        int idx = text.indexOf("?token=") + "?token=".length();
        int end = text.indexOf('\n', idx);
        return (end > idx ? text.substring(idx, end) : text.substring(idx)).trim();
    }

    @Test
    void forgotPassword_returnsIdenticalMessage_andStoresOnlyTokenHash() throws Exception {
        String email = "forgot-same@example.com";
        registerAndGetToken(email);

        MvcResult unknownRes = mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@example.com\"}"))
                .andExpect(status().isOk())
                .andReturn();

        MvcResult knownRes = mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email))))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(knownRes.getResponse().getContentAsString())
                .isEqualTo(unknownRes.getResponse().getContentAsString());

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(1)).send(captor.capture());

        String rawToken = extractRawToken(captor.getValue());
        assertThat(tokenRepository.findByTokenHash(rawToken)).isEmpty();
        assertThat(tokenRepository.findByTokenHash(PasswordResetService.sha256Hex(rawToken))).isPresent();
    }

    @Test
    void resetPassword_invalidatesOldSessions_andUnusedTokens() throws Exception {
        String email = "reset-flow@example.com";
        String oldJwt = registerAndGetToken(email);

        // Old JWT works before reset
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + oldJwt))
                .andExpect(status().isOk());

        // Request two reset tokens
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email))))
                .andExpect(status().isOk());

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(2)).send(captor.capture());
        String token1 = extractRawToken(captor.getAllValues().get(0));
        String token2 = extractRawToken(captor.getAllValues().get(1));

        // Reset using token2
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "token", token2,
                                "password", "NewStrongPass456!",
                                "confirmPassword", "NewStrongPass456!"
                        ))))
                .andExpect(status().isOk());

        // Old JWT is now rejected
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + oldJwt))
                .andExpect(status().isUnauthorized());

        // Reusing token2 fails
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "token", token2,
                                "password", "AnotherPass789!",
                                "confirmPassword", "AnotherPass789!"
                        ))))
                .andExpect(status().isBadRequest());

        // Unused token1 was also invalidated
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "token", token1,
                                "password", "AnotherPass789!",
                                "confirmPassword", "AnotherPass789!"
                        ))))
                .andExpect(status().isBadRequest());

        // Login with new password succeeds
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "NewStrongPass456!"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(loginRes.getResponse().getContentAsString());
        String newJwt = json.get("token").asText();

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + newJwt))
                .andExpect(status().isOk());
    }

    @Test
    void resetPassword_rejectsExpiredAndMismatchedTokens() throws Exception {
        String email = "expired-reset@example.com";
        registerAndGetToken(email);
        UUID ownerId = ownerRepository.findByEmailIgnoreCase(email).orElseThrow().getId();

        String rawExpired = "expired-raw-token-value";
        tokenRepository.save(new PasswordResetToken(
                UUID.randomUUID(),
                ownerId,
                PasswordResetService.sha256Hex(rawExpired),
                Instant.now().minus(1, ChronoUnit.MINUTES)
        ));

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "token", rawExpired,
                                "password", "NewStrongPass456!",
                                "confirmPassword", "NewStrongPass456!"
                        ))))
                .andExpect(status().isBadRequest());

        // Mismatched passwords rejected
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "token", rawExpired,
                                "password", "NewStrongPass456!",
                                "confirmPassword", "DifferentPass456!"
                        ))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void forgotPassword_isRateLimited() throws Exception {
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(post("/api/auth/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"ratelimit@example.com\"}"))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ratelimit@example.com\"}"))
                .andExpect(status().isTooManyRequests());
    }
}
