package com.hengzhi.analytics;

import com.hengzhi.analytics.domain.Role;
import com.hengzhi.analytics.domain.UserAccount;
import com.hengzhi.analytics.repo.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthAccessTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserAccountRepository userAccountRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        if (userAccountRepository.findByUsername("analyst").isEmpty()) {
            UserAccount account = new UserAccount();
            account.setUsername("analyst");
            account.setPasswordHash(passwordEncoder.encode("Analyst@2026"));
            account.setDisplayName("经营分析员");
            account.setRole(Role.ANALYST);
            userAccountRepository.save(account);
        }
    }

    @Test
    void dashboardApiRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/analytics/dashboard")
                        .param("from", "2026-12-01")
                        .param("to", "2026-12-20"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("未登录或会话已过期"));
    }

    @Test
    void loggedInUserCanAccessDashboard() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"analyst\",\"password\":\"Analyst@2026\"}"))
                .andExpect(status().isOk())
                .andReturn();

        mockMvc.perform(get("/api/analytics/dashboard")
                        .param("from", "2026-12-01")
                        .param("to", "2026-12-20")
                        .session((org.springframework.mock.web.MockHttpSession) login.getRequest().getSession()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderCount").exists());
    }
}
