package com.shramii;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shramii.common.SignatureUtil;
import com.shramii.tracking.LocationPingRepository;
import com.shramii.user.AppUser;
import com.shramii.user.Role;
import com.shramii.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Integration tests: real Spring Security + JPA (H2). Mongo is mocked. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccessControlTest {
    private static final String PASSWORD = "Passw0rd!";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @MockBean LocationPingRepository pings;

    @Test
    void noTokenGets401() throws Exception {
        mvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
    }

    @Test
    void garbageTokenGets401() throws Exception {
        mvc.perform(get("/api/orders").header(HttpHeaders.AUTHORIZATION, "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerCallingAdminApiGets403() throws Exception {
        String token = signup("c403@test.com", "CUSTOMER");

        mvc.perform(patch("/api/orders/1/assign").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"agentId\":2}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidOrderInputReturnsFieldErrors() throws Exception {
        String token = signup("cval@test.com", "CUSTOMER");

        mvc.perform(post("/api/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"item\":\"\",\"address\":\"x\",\"amount\":-5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.item").exists())
                .andExpect(jsonPath("$.fieldErrors.amount").exists());
    }

    @Test
    void customerCannotReadAnotherCustomersOrder() throws Exception {
        String owner = signup("owner@test.com", "CUSTOMER");
        String stranger = signup("stranger@test.com", "CUSTOMER");
        long orderId = createOrder(owner);

        mvc.perform(get("/api/orders/" + orderId).header(HttpHeaders.AUTHORIZATION, "Bearer " + stranger))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/orders/" + orderId).header(HttpHeaders.AUTHORIZATION, "Bearer " + owner))
                .andExpect(status().isOk());
    }

    @Test
    void fullOrderLifecycleCreatedPaidAssignedDelivered() throws Exception {
        long agentId = createUser("flow-agent@test.com", Role.AGENT).getId();
        createUser("flow-admin@test.com", Role.ADMIN);
        String customer = signup("flow-cust@test.com", "CUSTOMER");
        String admin = login("flow-admin@test.com");
        String agent = login("flow-agent@test.com");

        long orderId = createOrder(customer);

        String rzpOrderId = json(mvc.perform(post("/api/payments/create-order")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + customer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"orderId\":" + orderId + "}"))
                .andExpect(status().isOk())).get("razorpayOrderId").asText();
        String signature = SignatureUtil.hmacSha256Hex("test_secret", rzpOrderId + "|pay_test_1");
        mvc.perform(post("/api/payments/verify").header(HttpHeaders.AUTHORIZATION, "Bearer " + customer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpayOrderId\":\"" + rzpOrderId + "\",\"razorpayPaymentId\":\"pay_test_1\",\"razorpaySignature\":\"" + signature + "\"}"))
                .andExpect(status().isOk());

        mvc.perform(patch("/api/orders/" + orderId + "/assign").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"agentId\":" + agentId + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ASSIGNED"));

        mvc.perform(patch("/api/orders/" + orderId + "/status").header(HttpHeaders.AUTHORIZATION, "Bearer " + agent)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DELIVERED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DELIVERED"));
    }

    // ---------- helpers ----------
    private AppUser createUser(String email, Role role) {
        AppUser u = new AppUser();
        u.setName(email);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(PASSWORD));
        u.setRole(role);
        return users.save(u);
    }

    private String signup(String email, String role) throws Exception {
        return json(mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"T\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\",\"role\":\"" + role + "\"}"))
                .andExpect(status().isCreated())).get("token").asText();
    }

    private String login(String email) throws Exception {
        return json(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())).get("token").asText();
    }

    private long createOrder(String customerToken) throws Exception {
        return json(mvc.perform(post("/api/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"item\":\"Parcel\",\"address\":\"Bhubaneswar\",\"amount\":250}"))
                .andExpect(status().isCreated())).get("id").asLong();
    }

    private JsonNode json(ResultActions r) throws Exception {
        return mapper.readTree(r.andReturn().getResponse().getContentAsString());
    }
}
