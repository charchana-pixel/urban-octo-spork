package com.learning.ExpenseTracker;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIntegrationTest extends AbstractIntegrationTest {

    private void register(String username, String password, int expectedStatus) throws Exception {
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", username, "password", password))))
                .andExpect(status().is(expectedStatus));
    }

    @Test
    void registersUserAndStoresBcryptHash() throws Exception {
        register("alice", PASSWORD, 201);

        String stored = userRepository.findByUsername("alice").orElseThrow().getPassword();
        org.junit.jupiter.api.Assertions.assertTrue(stored.startsWith("$2"));
        org.junit.jupiter.api.Assertions.assertNotEquals(PASSWORD, stored);
    }

    @Test
    void duplicateUsernameReturns409EvenWithDifferentCase() throws Exception {
        register("alice", PASSWORD, 201);

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "ALICE", "password", PASSWORD))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void rejectsInvalidUsernameAndPassword() throws Exception {
        register("ab", PASSWORD, 400);                 // too short
        register("bad name!", PASSWORD, 400);          // illegal characters
        register("validuser", "short1", 400);          // password too short
        register("validuser", "onlyletters", 400);     // no digit
        register("validuser", "12345678", 400);        // no letter

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "", "password", ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.username").exists())
                .andExpect(jsonPath("$.password").exists());
    }

    @Test
    void loginReturnsJwtForValidCredentials() throws Exception {
        register("alice", PASSWORD, 201);

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "Alice", "password", PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", startsWith("eyJ")));
    }

    @Test
    void loginRejectsWrongPasswordAndUnknownUserWithSameResponse() throws Exception {
        register("alice", PASSWORD, 201);

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "alice", "password", "WrongPass1"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password."));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "nobody", "password", PASSWORD))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password."));
    }
}
