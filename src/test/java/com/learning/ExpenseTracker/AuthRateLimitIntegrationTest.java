package com.learning.ExpenseTracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.ExpenseTracker.security.AuthRateLimitFilter;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = {
        "app.rate-limit.enabled=true",
        "app.rate-limit.login.capacity=3",
        "app.rate-limit.login.window-seconds=60",
        "app.rate-limit.register.capacity=2",
        "app.rate-limit.register.window-seconds=3600"
})
class AuthRateLimitIntegrationTest extends AbstractIntegrationTest {

    private MockHttpServletRequestBuilder login(String remoteAddress) throws Exception {
        return post("/auth/login")
                .with(request -> {
                    request.setRemoteAddr(remoteAddress);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("username", "nobody", "password", "Wrong12345")));
    }

    @Test
    void loginIsLimitedPerClientAndAnswers429() throws Exception {
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(login("203.0.113.10")).andExpect(status().isUnauthorized());
        }

        mockMvc.perform(login("203.0.113.10"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.message", containsString("Too many attempts")));

        // A different client is not affected
        mockMvc.perform(login("203.0.113.20")).andExpect(status().isUnauthorized());
    }

    @Test
    void forgedForwardedForHeaderDoesNotBypassTheLimit() throws Exception {
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(login("203.0.113.30").header("X-Forwarded-For", "198.51.100." + i))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(login("203.0.113.30").header("X-Forwarded-For", "198.51.100.99"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void registrationHasItsOwnLimit() throws Exception {
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/auth/register")
                            .with(request -> {
                                request.setRemoteAddr("203.0.113.40");
                                return request;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(Map.of("username", "limited" + i, "password", PASSWORD))))
                    .andExpect(status().isCreated());
        }
        mockMvc.perform(post("/auth/register")
                        .with(request -> {
                            request.setRemoteAddr("203.0.113.40");
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "limited9", "password", PASSWORD))))
                .andExpect(status().isTooManyRequests());

        assertThat(userRepository.findByUsername("limited9")).isEmpty();
    }

    @Test
    void healthEndpointIsPublicAndMinimal() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void onlyTheEntryAddedByTheTrustedProxyIsUsed() {
        AuthRateLimitFilter behindOneProxy =
                new AuthRateLimitFilter(true, 1, 60, 1, 60, 100, 1, new ObjectMapper());

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/auth/login");
        request.setRemoteAddr("10.0.0.1"); // the proxy
        request.addHeader("X-Forwarded-For", "6.6.6.6, 203.0.113.50"); // forged entry, then the real client
        assertThat(behindOneProxy.clientAddressFor(request)).isEqualTo("203.0.113.50");

        MockHttpServletRequest direct = new MockHttpServletRequest("POST", "/auth/login");
        direct.setRemoteAddr("203.0.113.60");
        assertThat(behindOneProxy.clientAddressFor(direct)).isEqualTo("203.0.113.60");
    }
}
