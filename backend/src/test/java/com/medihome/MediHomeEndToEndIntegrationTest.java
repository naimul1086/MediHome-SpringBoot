package com.medihome;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medihome.dto.AdminAndChatDtos;
import com.medihome.entity.User;
import com.medihome.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MediHomeEndToEndIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void fullCustomerAndAdminAndChatWorkflow() throws Exception {
        // 1. User Registration
        String customerEmail = "e2e_customer@medihome.test";
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "name", "Naimul Customer",
                        "email", customerEmail,
                        "phone", "01711112222",
                        "password", "pass1234",
                        "confirmPassword", "pass1234"
                ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 2. Email Verification
        User registered = userRepository.findByEmailIgnoreCase(customerEmail).orElseThrow();
        assertFalse(registered.isVerified());
        assertNotNull(registered.getVerificationCode());

        mockMvc.perform(post("/api/auth/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "email", customerEmail,
                        "code", registered.getVerificationCode()
                ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 3. Unauthenticated check, Login (with HttpOnly cookie) & WS Token & Logout
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "email", customerEmail,
                        "password", "pass1234"
                ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(cookie().exists("medihome_token"))
                .andReturn();
        String customerToken = objectMapper.readTree(loginResult.getResponse().getContentAsString()).get("token").asText();
        jakarta.servlet.http.Cookie authCookie = loginResult.getResponse().getCookie("medihome_token");
        assertNotNull(authCookie);

        mockMvc.perform(get("/api/auth/me")
                .cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(customerEmail));

        mockMvc.perform(get("/api/auth/ws-token")
                .cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());

        mockMvc.perform(post("/api/auth/logout")
                .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());

        // 4. Home & Medicine Browsing (search, category, price, pagination)
        mockMvc.perform(get("/api/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topProducts", hasSize(4)))
                .andExpect(jsonPath("$.totalMedicines", greaterThan(50)));

        MvcResult medSearchResult = mockMvc.perform(get("/api/medicines")
                .param("search", "Paracetamol")
                .param("category", "Pain Relief")
                .param("price_range", "under100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.medicines", hasSize(greaterThanOrEqualTo(1))))
                .andReturn();
        Long medicineId = objectMapper.readTree(medSearchResult.getResponse().getContentAsString())
                .get("medicines").get(0).get("id").asLong();

        // 5. Medicine Details
        mockMvc.perform(get("/api/medicines/" + medicineId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.medicine.id").value(medicineId))
                .andExpect(jsonPath("$.recommendedMedicines", hasSize(4)));

        // 6. Add to Cart
        mockMvc.perform(post("/api/cart/items")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "medicineId", medicineId,
                        "quantity", 2
                ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartCount").value(1));

        MvcResult cartRes = mockMvc.perform(get("/api/cart")
                .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andReturn();
        Long cartId = objectMapper.readTree(cartRes.getResponse().getContentAsString())
                .get("items").get(0).get("cartId").asLong();

        // 7. Update Cart
        mockMvc.perform(put("/api/cart/items/" + cartId)
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("action", "increase"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(3));

        // 8. Checkout Preview & Promo Validation
        mockMvc.perform(get("/api/checkout/preview")
                .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("cart"))
                .andExpect(jsonPath("$.items", hasSize(1)));

        mockMvc.perform(post("/api/checkout/promo")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "promoCode", "WELCOME10",
                        "subtotal", 45.00,
                        "deliveryFee", 70.00
                ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));

        // 9. Place Order & Order Confirmation
        MvcResult orderRes = mockMvc.perform(post("/api/orders")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.ofEntries(
                        Map.entry("firstName", "Naimul"),
                        Map.entry("lastName", "Customer"),
                        Map.entry("email", customerEmail),
                        Map.entry("phone", "01711112222"),
                        Map.entry("address", "12 Dhanmondi"),
                        Map.entry("city", "Dhaka"),
                        Map.entry("postalCode", "1205"),
                        Map.entry("paymentMethod", "cod"),
                        Map.entry("deliveryOption", "standard"),
                        Map.entry("source", "cart"),
                        Map.entry("items", List.of(Map.of(
                                "id", medicineId,
                                "name", "Paracetamol 500mg",
                                "price", 15.00,
                                "quantity", 3
                        )))
                ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();
        String orderIdsParam = objectMapper.readTree(orderRes.getResponse().getContentAsString())
                .get("orderIdsParam").asText();

        mockMvc.perform(get("/api/orders/confirmation")
                .param("orderIds", orderIdsParam)
                .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders", hasSize(1)));

        // 10. Invoice
        mockMvc.perform(get("/api/orders/invoice")
                .param("orderIds", orderIdsParam)
                .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amountInWords").value(containsString("Taka Only")))
                .andExpect(jsonPath("$.companyInfo.name").value("MediHome"));

        // 11. Prescription Upload & Create Order from Prescription
        MockMultipartFile rxFile = new MockMultipartFile(
                "prescriptionFile", "rx.png", MediaType.IMAGE_PNG_VALUE, new byte[]{1, 2, 3, 4}
        );
        MvcResult rxResult = mockMvc.perform(multipart("/api/prescriptions")
                .file(rxFile)
                .param("patientName", "Naimul Patient")
                .param("patientAge", "28")
                .param("patientPhone", "01711112222")
                .param("patientEmail", customerEmail)
                .param("patientAddress", "Dhaka")
                .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();
        Long rxId = objectMapper.readTree(rxResult.getResponse().getContentAsString())
                .get("prescription").get("id").asLong();

        mockMvc.perform(post("/api/prescriptions/" + rxId + "/order")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "patientName", "Naimul Patient",
                        "patientPhone", "01711112222",
                        "patientEmail", customerEmail,
                        "patientAddress", "Dhaka",
                        "specialInstructions", "Call before delivery"
                ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 12. Review Submission
        mockMvc.perform(post("/api/reviews")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "medicineId", medicineId,
                        "rating", 5.0,
                        "reviewText", "Fast delivery and authentic medicine!"
                ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 13. Contact & Newsletter
        mockMvc.perform(post("/api/contact")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "name", "Naimul",
                        "email", "contact_user@test.com",
                        "subject", "Support",
                        "message", "Great service!",
                        "newsletter", true
                ))))
                .andExpect(status().isOk());

        // 14. Admin Login & Admin Management Operations
        User admin = new User();
        admin.setName("System Admin");
        admin.setEmail("admin_e2e@medihome.test");
        admin.setPassword(passwordEncoder.encode("admin1234"));
        admin.setRole("admin");
        admin.setVerified(true);
        userRepository.save(admin);

        // Ensure customer cannot call admin endpoint
        mockMvc.perform(get("/api/admin/dashboard")
                .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        MvcResult adminLoginRes = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "email", "admin_e2e@medihome.test",
                        "password", "admin1234"
                ))))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminLoginRes.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(get("/api/admin/dashboard")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOrders", greaterThanOrEqualTo(2)));

        // Admin add/edit/delete medicine
        MvcResult createdMed = mockMvc.perform(multipart("/api/admin/medicines")
                .param("medicineName", "TestMed 100mg")
                .param("medicinePrice", "55.00")
                .param("medicineStock", "40")
                .param("medicineRating", "4.5")
                .param("medicineCategory", "Vitamins")
                .param("medicineDetails", "Test details")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        Long createdMedId = objectMapper.readTree(createdMed.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(delete("/api/admin/medicines/" + createdMedId)
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // Admin reports & CSV export
        mockMvc.perform(get("/api/admin/reports")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.medicineNames").isArray());

        mockMvc.perform(get("/api/admin/export/orders")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")));

        // 15. Live Chat via Real WebSocket STOMP + History & Read Tracking
        WebSocketStompClient stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new MappingJackson2MessageConverter());

        StompHeaders customerConnectHeaders = new StompHeaders();
        customerConnectHeaders.add("Authorization", "Bearer " + customerToken);

        StompHeaders adminConnectHeaders = new StompHeaders();
        adminConnectHeaders.add("Authorization", "Bearer " + adminToken);

        CompletableFuture<AdminAndChatDtos.ChatMessagePayload> adminReceivedFuture = new CompletableFuture<>();
        CompletableFuture<AdminAndChatDtos.ChatMessagePayload> customerReceivedFuture = new CompletableFuture<>();

        StompSession adminSession = stompClient.connectAsync(
                "ws://localhost:" + port + "/ws",
                new WebSocketHttpHeaders(),
                adminConnectHeaders,
                new StompSessionHandlerAdapter() {}
        ).get(5, TimeUnit.SECONDS);

        adminSession.subscribe("/topic/admin", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return AdminAndChatDtos.ChatMessagePayload.class;
            }
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                AdminAndChatDtos.ChatMessagePayload msg = (AdminAndChatDtos.ChatMessagePayload) payload;
                if (msg.senderId() != 0L) {
                    adminReceivedFuture.complete(msg);
                }
            }
        });

        StompSession customerSession = stompClient.connectAsync(
                "ws://localhost:" + port + "/ws",
                new WebSocketHttpHeaders(),
                customerConnectHeaders,
                new StompSessionHandlerAdapter() {}
        ).get(5, TimeUnit.SECONDS);

        customerSession.subscribe("/topic/user." + registered.getId(), new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return AdminAndChatDtos.ChatMessagePayload.class;
            }
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                AdminAndChatDtos.ChatMessagePayload msg = (AdminAndChatDtos.ChatMessagePayload) payload;
                if (msg.senderId() == 0L) {
                    customerReceivedFuture.complete(msg);
                }
            }
        });

        // Customer sends message to admin
        customerSession.send("/app/chat.send", new AdminAndChatDtos.ChatSendRequest(
                registered.getId(), registered.getName(), "admin", "Hello Pharmacist, need help!"
        ));
        AdminAndChatDtos.ChatMessagePayload adminGot = adminReceivedFuture.get(5, TimeUnit.SECONDS);
        assertEquals("Hello Pharmacist, need help!", adminGot.message());
        assertEquals("admin", adminGot.receiver());

        // Admin replies to customer
        adminSession.send("/app/chat.send", new AdminAndChatDtos.ChatSendRequest(
                0L, admin.getName(), String.valueOf(registered.getId()), "Sure! How can we assist you?"
        ));
        AdminAndChatDtos.ChatMessagePayload customerGot = customerReceivedFuture.get(5, TimeUnit.SECONDS);
        assertEquals("Sure! How can we assist you?", customerGot.message());
        assertEquals(0L, customerGot.senderId());

        // Verify persisted chat history & unread count REST APIs
        mockMvc.perform(get("/api/admin/chat/customers")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].senderId").value(registered.getId()))
                .andExpect(jsonPath("$[0].unreadCount").value(1));

        mockMvc.perform(get("/api/admin/chat/messages/" + registered.getId())
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        adminSession.disconnect();
        customerSession.disconnect();
    }
}
