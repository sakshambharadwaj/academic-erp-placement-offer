package com.example.backend.controller;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.backend.entity.Account;
import com.example.backend.entity.AccountRole;
import com.example.backend.repository.AccountRepository;
import com.example.backend.service.AccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AccountControllerTests {

  @Autowired private MockMvc mockMvc;

  @Autowired private AccountRepository accountRepository;

  @Autowired private AccountService accountService;

  @Autowired private PasswordEncoder passwordEncoder;

  @BeforeEach
  void clearAccounts() {
    accountRepository.deleteAll();
    accountRepository.flush();
  }

  @Test
  void registrationCreatesNormalUserWithHashedPassword() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"email":"Student@Example.edu","password":"student-password"}
                    """))
        .andExpect(status().isCreated());

    Account account = accountRepository.findByEmail("student@example.edu").orElseThrow();
    assertNotEquals("student-password", account.getPasswordHash());
    assertTrue(passwordEncoder.matches("student-password", account.getPasswordHash()));
    org.junit.jupiter.api.Assertions.assertEquals(AccountRole.USER, account.getRole());
  }

  @Test
  void normalUserCanLogInAndViewCourseCatalog() throws Exception {
    accountService.register("student@example.edu", "student-password");

    MvcResult login =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .param("email", "student@example.edu")
                    .param("password", "student-password"))
            .andExpect(status().isOk())
            .andReturn();
    MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
    assertNotNull(session);

    mockMvc
        .perform(get("/api/auth/me").session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("student@example.edu"))
        .andExpect(jsonPath("$.role").value("USER"))
        .andExpect(jsonPath("$.hasLocalPassword").value(true));
    mockMvc
        .perform(get("/api/courses").session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray());
  }

  @Test
  void allowlistedEmailCannotSelfRegisterAsAdmin() throws Exception {
    accountService.register("admin@example.edu", "local-password");

    MvcResult login =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .param("email", "admin@example.edu")
                    .param("password", "local-password"))
            .andExpect(status().isOk())
            .andReturn();
    MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

    mockMvc
        .perform(get("/api/auth/me").session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("USER"));
  }

  @Test
  void googleProvisionedAdminCanSetPasswordAndLogInLocally() throws Exception {
    accountService.synchronizeGoogleAccount(
        "admin@example.edu", "https://accounts.google.com", "admin-sub", true);
    assertNull(accountRepository.findByEmail("admin@example.edu").orElseThrow().getPasswordHash());
    accountService.setPassword("admin@example.edu", "verified-password");

    MvcResult login =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .param("email", "admin@example.edu")
                    .param("password", "verified-password"))
            .andExpect(status().isOk())
            .andReturn();
    MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
    assertNotNull(session);

    mockMvc
        .perform(get("/api/auth/me").session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("ADMIN"));
    mockMvc.perform(get("/api/courses").session(session)).andExpect(status().isOk());
  }
}
