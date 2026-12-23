package com.livemenu;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.livemenu.security.AuthRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LiveMenuIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthRateLimiter rateLimiter;

    @BeforeEach
    void resetRateLimiter() {
        rateLimiter.reset();
    }

    private record OwnerSession(String token, String slug, UUID restaurantId) {}

    private OwnerSession registerOwner(String email, String restaurantName) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "email", email,
                "password", "StrongPass123!",
                "restaurantName", restaurantName,
                "inviteCode", "test-invite-code"
        ));
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new OwnerSession(
                json.get("token").asText(),
                json.get("slug").asText(),
                UUID.fromString(json.get("restaurantId").asText())
        );
    }

    @Test
    void fullMenuLifecycle_dropUndoDeleteRenameAndQr() throws Exception {
        OwnerSession owner = registerOwner("owner1@example.com", "Spice Garden");

        // 1. Download QR PNG and verify PNG magic bytes
        byte[] qrBytes = mockMvc.perform(get("/api/owner/restaurant/qr")
                        .header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(qrBytes.length).isGreaterThan(100);
        assertThat(qrBytes[0]).isEqualTo((byte) 0x89);
        assertThat(qrBytes[1]).isEqualTo((byte) 'P');

        // 2. Rename restaurant -> slug must stay immutable
        String updateProfile = objectMapper.writeValueAsString(Map.of(
                "name", "Spice Garden Bistro",
                "address", "12 MG Road, Bengaluru",
                "phone", "+91 98765 43210",
                "openingHours", "11:00 AM - 11:00 PM",
                "timezone", "Asia/Kolkata",
                "dayResetTime", "04:00:00"
        ));
        mockMvc.perform(put("/api/owner/restaurant")
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateProfile))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value(owner.slug()))
                .andExpect(jsonPath("$.name").value("Spice Garden Bistro"));

        // 3. Create category & two items
        MvcResult catRes = mockMvc.perform(post("/api/owner/categories")
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Starters\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String categoryId = objectMapper.readTree(catRes.getResponse().getContentAsString()).get("id").asText();

        String item1Body = objectMapper.writeValueAsString(Map.of(
                "categoryId", categoryId,
                "name", "Paneer Tikka",
                "description", "Char-grilled cottage cheese",
                "priceInr", 260.00,
                "veg", true
        ));
        MvcResult item1Res = mockMvc.perform(post("/api/owner/items")
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(item1Body))
                .andExpect(status().isCreated())
                .andReturn();
        String item1Id = objectMapper.readTree(item1Res.getResponse().getContentAsString()).get("id").asText();

        // 4. Public menu shows Paneer Tikka
        mockMvc.perform(get("/api/public/menus/" + owner.slug()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restaurant.name").value("Spice Garden Bistro"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Paneer Tikka"));

        // 5. Drop for today -> hidden from public menu
        mockMvc.perform(post("/api/owner/items/" + item1Id + "/drop")
                        .header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.droppedToday").value(true));

        mockMvc.perform(get("/api/public/menus/" + owner.slug()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));

        // 6. Undo -> restored immediately on public menu
        mockMvc.perform(post("/api/owner/items/" + item1Id + "/restore")
                        .header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.droppedToday").value(false));

        mockMvc.perform(get("/api/public/menus/" + owner.slug()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));

        // 7. Delete item -> never returns
        mockMvc.perform(delete("/api/owner/items/" + item1Id)
                        .header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/public/menus/" + owner.slug()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void ownerIsolation_ownerBCannotReadOrModifyOwnerAData() throws Exception {
        OwnerSession ownerA = registerOwner("ownera@example.com", "Owner A Kitchen");
        OwnerSession ownerB = registerOwner("ownerb@example.com", "Owner B Kitchen");

        MvcResult catRes = mockMvc.perform(post("/api/owner/categories")
                        .header("Authorization", "Bearer " + ownerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Mains\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String catAId = objectMapper.readTree(catRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult itemRes = mockMvc.perform(post("/api/owner/items")
                        .header("Authorization", "Bearer " + ownerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "categoryId", catAId,
                                "name", "Dal Tadka",
                                "priceInr", 180,
                                "veg", true
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String itemAId = objectMapper.readTree(itemRes.getResponse().getContentAsString()).get("id").asText();

        // Owner B cannot drop, delete, or rename Owner A's resources
        mockMvc.perform(post("/api/owner/items/" + itemAId + "/drop")
                        .header("Authorization", "Bearer " + ownerB.token()))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/owner/items/" + itemAId)
                        .header("Authorization", "Bearer " + ownerB.token()))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/owner/categories/" + catAId)
                        .header("Authorization", "Bearer " + ownerB.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hacked\"}"))
                .andExpect(status().isNotFound());

        // Owner B cannot reorder Owner A's category
        mockMvc.perform(put("/api/owner/categories/reorder")
                        .header("Authorization", "Bearer " + ownerB.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("orderedIds", List.of(catAId)))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void imageUpload_rejectsNonImageBytesAndAcceptsValidPng() throws Exception {
        OwnerSession owner = registerOwner("upload@example.com", "Upload Cafe");

        MockMultipartFile fakeFile = new MockMultipartFile(
                "file", "evil.png", "image/png", "not-a-real-png".getBytes());
        mockMvc.perform(multipart("/api/owner/restaurant/logo")
                        .file(fakeFile)
                        .header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isBadRequest());

        byte[] minimalPng = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00};
        MockMultipartFile validPng = new MockMultipartFile(
                "file", "logo.png", "image/png", minimalPng);
        mockMvc.perform(multipart("/api/owner/restaurant/logo")
                        .file(validPng)
                        .header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logoUrl").isNotEmpty());
    }

    @Test
    void loginRateLimiter_blocksExcessiveAttempts() throws Exception {
        registerOwner("ratelimit@example.com", "Rate Limit Bistro");
        String badLogin = objectMapper.writeValueAsString(Map.of(
                "email", "ratelimit@example.com",
                "password", "WrongPassword!"
        ));

        for (int i = 0; i < 9; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(badLogin))
                    .andExpect(status().isUnauthorized());
        }

        // 11th total auth attempt in window (1 register + 9 logins = 10 allowed, next = 429)
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badLogin))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void register_rejectsInvalidInviteCode() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "email", "uninvited@example.com",
                "password", "StrongPass123!",
                "restaurantName", "Blocked Cafe",
                "inviteCode", "wrong-code"
        ));
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void sseSubscription_connectsSuccessfully() throws Exception {
        OwnerSession owner = registerOwner("sse@example.com", "SSE Diner");

        mockMvc.perform(get("/api/public/menus/" + owner.slug() + "/events"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Accel-Buffering", "no"));
    }
}
