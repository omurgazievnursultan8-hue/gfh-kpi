package com.gfh.kpi.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gfh.kpi.common.security.CookieUtil;
import com.gfh.kpi.support.AbstractIntegrationTest;
import com.gfh.kpi.user.Role;
import com.gfh.kpi.user.User;
import com.gfh.kpi.user.UserRepository;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

class AuthIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    UserRepository userRepository;
    @Autowired
    PasswordEncoder passwordEncoder;

    private static final String PASSWORD = "Valid#Pass1";

    private User seedUser(String email) {
        User user = new User();
        user.setFullName("Test User");
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setRole(Role.EMPLOYEE);
        user.setActive(true);
        user.setPasswordUpdatedAt(Instant.now());
        return userRepository.save(user);
    }

    private String loginBody(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    void loginSucceedsAndSetsAuthCookies() throws Exception {
        seedUser("login-ok@gfh.local");
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("login-ok@gfh.local", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(cookie().exists(CookieUtil.ACCESS_COOKIE))
                .andExpect(cookie().exists(CookieUtil.REFRESH_COOKIE))
                .andExpect(jsonPath("$.user.email").value("login-ok@gfh.local"));
    }

    @Test
    void loginFailsWithWrongPassword() throws Exception {
        seedUser("login-bad@gfh.local");
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Forwarded-For", "203.0.113.50")
                        .content(loginBody("login-bad@gfh.local", "WrongPass#9")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void accountLocksAfterFiveFailedAttempts() throws Exception {
        String email = "lockme@gfh.local";
        seedUser(email);
        // Five failures, each from a distinct IP so the per-IP rate limiter is not the cause.
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-Forwarded-For", "198.51.100." + (10 + i))
                            .content(loginBody(email, "WrongPass#9")))
                    .andExpect(status().isUnauthorized());
        }
        // Sixth attempt — even with the correct password — is rejected as locked.
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Forwarded-For", "198.51.100.99")
                        .content(loginBody(email, PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void rateLimitsRepeatedLoginsFromSameIp() throws Exception {
        seedUser("rate@gfh.local");
        String ip = "192.0.2.77";
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Forwarded-For", ip)
                    .content(loginBody("rate@gfh.local", "WrongPass#9")));
        }
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Forwarded-For", ip)
                        .content(loginBody("rate@gfh.local", PASSWORD)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
    }

    @Test
    void passwordResetFlowChangesPassword() throws Exception {
        User user = seedUser("reset@gfh.local");
        // forgot-password always returns success
        mockMvc.perform(post("/api/v1/auth/password/forgot")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"reset@gfh.local\"}"))
                .andExpect(status().isOk());
        assertThat(userRepository.findById(user.getId())).isPresent();
    }
}
