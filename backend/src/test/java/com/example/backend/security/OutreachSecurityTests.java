package com.example.backend.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.backend.entity.*;
import com.example.backend.repository.*;
import com.example.backend.service.AccountService;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@SpringBootTest(properties = "app.security.outreach-department-id=1")
@AutoConfigureMockMvc
@Transactional
class OutreachSecurityTests {
  @Autowired MockMvc mvc;
  @Autowired AccountService service;
  @Autowired AccountRepository accounts;
  @Autowired EmployeeRepository employees;
  @Autowired DepartmentRepository departments;
  @Autowired OutreachAuthorization outreach;
  @Autowired GoogleAccountMapper mapper;
  @Autowired jakarta.persistence.EntityManager em;
  private Department outreachDepartment;
  private static final String ISSUER = "https://accounts.google.com";

  @Autowired OrganisationRepository organisations;
  private Long organisationId;

  private String offerBody() {
    return "{\"organisationId\":"
        + organisationId
        + ",\"profile\":\"Engineer\",\"description\":\"Description\",\"domainIds\":[],\"specialisationIds\":[],\"maximumIntake\":1}";
  }

  @BeforeEach
  void setup() {
    organisationId =
        organisations.saveAndFlush(new Organisation("Security fixture", "Address")).getId();
    accounts.deleteAll();
    accounts.flush();
    employees.deleteAll();
    employees.flush();
    departments.deleteAll();
    departments.flush();
    em.createNativeQuery("ALTER TABLE departments ALTER COLUMN department_id RESTART WITH 1")
        .executeUpdate();
    outreachDepartment = departments.saveAndFlush(new Department("Outreach", 20));
  }

  Account google(String email, boolean admin) {
    return service.synchronizeGoogleAccount(email, ISSUER, email + "-sub", admin);
  }

  MockHttpSession login(String email, String password) throws Exception {
    return (MockHttpSession)
        mvc.perform(
                post("/api/auth/login")
                    .with(csrf())
                    .param("email", email)
                    .param("password", password))
            .andExpect(status().isOk())
            .andReturn()
            .getRequest()
            .getSession(false);
  }

  MockHttpSession linkedSession(String email) throws Exception {
    employees.saveAndFlush(new Employee(email, outreachDepartment));
    google(email, false);
    service.setPassword(email, "valid-password");
    return login(email, "valid-password");
  }

  @Test
  void anonymousDenied() throws Exception {
    mvc.perform(
            post("/api/placements")
                .contentType("application/json")
                .content(offerBody())
                .with(csrf()))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  void ordinaryUserCannotSelfAssignEmployeeOrRole() throws Exception {
    mvc.perform(
            post("/api/auth/register")
                .with(csrf())
                .contentType("application/json")
                .content(
                    "{\"email\":\"ordinary@example.edu\",\"password\":\"valid-password\",\"role\":\"ADMIN\",\"department\":1,\"employeeId\":1}"))
        .andExpect(status().isCreated());
    var session = login("ordinary@example.edu", "valid-password");
    mvc.perform(
            post("/api/placements")
                .contentType("application/json")
                .content(offerBody())
                .session(session)
                .with(csrf()))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/auth/me").session(session))
        .andExpect(jsonPath("$.role").value("USER"))
        .andExpect(jsonPath("$.canCreatePlacement").value(false));
    assertEquals(0, employees.count());
  }

  @Test
  void adminWithoutEmployeeIsDenied() throws Exception {
    google("admin@example.edu", true);
    service.setPassword("admin@example.edu", "valid-password");
    mvc.perform(
            post("/api/placements")
                .contentType("application/json")
                .content(offerBody())
                .session(login("admin@example.edu", "valid-password"))
                .with(csrf()))
        .andExpect(status().isForbidden());
  }

  @Test
  void verifiedOutreachLocalSessionAllowedAndCourseWritesStillDenied() throws Exception {
    var session = linkedSession("employee@example.edu");
    mvc.perform(
            post("/api/placements")
                .contentType("application/json")
                .content(offerBody())
                .session(session)
                .with(csrf()))
        .andExpect(status().isCreated());
    mvc.perform(get("/api/auth/me").session(session))
        .andExpect(jsonPath("$.canCreatePlacement").value(true));
    mvc.perform(delete("/api/courses/1").session(session).with(csrf()))
        .andExpect(status().isForbidden());
  }

  @Test
  void googleSessionCanSetPasswordAndAccessOutreach() throws Exception {
    employees.saveAndFlush(new Employee("google@example.edu", outreachDepartment));
    var a = google("google@example.edu", false);
    var token =
        new OidcIdToken(
            "synthetic-test-token",
            Instant.now(),
            Instant.now().plusSeconds(60),
            Map.of(
                "iss",
                ISSUER,
                "sub",
                "google@example.edu-sub",
                "email",
                a.getEmail(),
                "email_verified",
                true));
    var oidc = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("ROLE_USER")), token);
    var principal = new GoogleAccountPrincipal(oidc, a);
    mvc.perform(
            post("/api/placements")
                .contentType("application/json")
                .content(offerBody())
                .with(oidcLogin().oidcUser(principal))
                .with(csrf()))
        .andExpect(status().isCreated());
    mvc.perform(
            post("/api/auth/password")
                .with(oidcLogin().oidcUser(principal))
                .with(csrf())
                .contentType("application/json")
                .content("{\"password\":\"valid-password\"}"))
        .andExpect(status().isNoContent());
    mvc.perform(get("/api/auth/me").session(login(a.getEmail(), "valid-password")))
        .andExpect(jsonPath("$.canCreatePlacement").value(true));
  }

  @Test
  void associationRevokedInExistingSessionAndNotRelinkedOnGoogleLogin() throws Exception {
    var session = linkedSession("revoked@example.edu");
    var a = accounts.findByEmail("revoked@example.edu").orElseThrow();
    a.setEmployee(null);
    accounts.saveAndFlush(a);
    mvc.perform(
            post("/api/placements")
                .contentType("application/json")
                .content(offerBody())
                .session(session)
                .with(csrf()))
        .andExpect(status().isForbidden());
    assertNull(google(a.getEmail(), false).getEmployee());
    mvc.perform(get("/api/auth/me").session(session))
        .andExpect(jsonPath("$.canCreatePlacement").value(false));
  }

  @Test
  void departmentChangeRevokesImmediately() throws Exception {
    var session = linkedSession("moved@example.edu");
    var employee = employees.findAllByEmailIgnoreCase("moved@example.edu").getFirst();
    employee.setDepartment(departments.saveAndFlush(new Department("Other", 20)));
    employees.saveAndFlush(employee);
    mvc.perform(
            post("/api/placements")
                .contentType("application/json")
                .content(offerBody())
                .session(session)
                .with(csrf()))
        .andExpect(status().isForbidden());
  }

  @Test
  void unverifiedPreclaimCannotAcquireIdentityOrEmployee() throws Exception {
    employees.saveAndFlush(new Employee("claimed@example.edu", outreachDepartment));
    service.register("claimed@example.edu", "attacker-password");
    var session = login("claimed@example.edu", "attacker-password");
    assertThrows(OAuth2AuthenticationException.class, () -> google("claimed@example.edu", true));
    var a = accounts.findByEmail("claimed@example.edu").orElseThrow();
    assertNull(a.getGoogleSubject());
    assertNull(a.getEmployee());
    assertEquals(AccountRole.USER, a.getRole());
    mvc.perform(
            post("/api/placements")
                .contentType("application/json")
                .content(offerBody())
                .session(session)
                .with(csrf()))
        .andExpect(status().isForbidden());
  }

  @Test
  void duplicateEmployeeEmailAndSubjectConflictsFailClosed() {
    employees.saveAndFlush(new Employee("duplicate@example.edu", outreachDepartment));
    employees.saveAndFlush(new Employee("DUPLICATE@example.edu", outreachDepartment));
    assertThrows(OAuth2AuthenticationException.class, () -> google("duplicate@example.edu", false));
    google("stable@example.edu", false);
    assertThrows(
        OAuth2AuthenticationException.class,
        () ->
            service.synchronizeGoogleAccount("stable@example.edu", ISSUER, "different-sub", false));
    assertThrows(
        OAuth2AuthenticationException.class,
        () ->
            service.synchronizeGoogleAccount(
                "changed@example.edu", ISSUER, "stable@example.edu-sub", false));
  }

  @Test
  void roleRevocationInvalidatesExistingSession() throws Exception {
    var a = google("admin@example.edu", true);
    service.setPassword(a.getEmail(), "valid-password");
    var session = login(a.getEmail(), "valid-password");
    a.setRole(AccountRole.USER);
    accounts.saveAndFlush(a);
    mvc.perform(get("/api/courses").session(session))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("SESSION_REVOKED"));
  }

  @Test
  void removedAdminAllowlistEntryCannotUseStoredAdminRole() throws Exception {
    var a = google("not-allowlisted@example.edu", true);
    service.setPassword(a.getEmail(), "valid-password");
    mvc.perform(get("/api/courses").session(login(a.getEmail(), "valid-password")))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void explicitSessionRevocationWorks() throws Exception {
    var session = linkedSession("session@example.edu");
    var a = accounts.findByEmail("session@example.edu").orElseThrow();
    a.revokeSessions();
    accounts.saveAndFlush(a);
    mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
  }

  @Test
  void csrfAndUnknownApisDeniedAndLogoutWorks() throws Exception {
    var session = linkedSession("logout@example.edu");
    mvc.perform(
            post("/api/placements")
                .contentType("application/json")
                .content(offerBody())
                .session(session))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
    mvc.perform(get("/api/unconfigured").session(session)).andExpect(status().isForbidden());
    mvc.perform(post("/logout").session(session).with(csrf()))
        .andExpect(status().is3xxRedirection());
    assertTrue(session.isInvalid());
    mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
  }

  @Test
  void missingConfigurationDeniesEvenLinkedEmployee() {
    employees.saveAndFlush(new Employee("config@example.edu", outreachDepartment));
    var a = google("config@example.edu", false);
    var p = new LocalAccountPrincipal(a);
    var auth = new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities());
    assertFalse(new OutreachAuthorization(accounts, 0L).canCreatePlacement(auth));
    assertFalse(new OutreachAuthorization(accounts, 999L).canCreatePlacement(auth));
  }

  @Test
  void passwordSetupRequiresGoogleSession() throws Exception {
    service.register("local@example.edu", "valid-password");
    mvc.perform(
            post("/api/auth/password")
                .session(login("local@example.edu", "valid-password"))
                .with(csrf())
                .contentType("application/json")
                .content("{\"password\":\"another-password\"}"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("REQUEST_REJECTED"));
  }

  @Test
  void unverifiedGoogleEmailRejectedBeforeAccountCreation() {
    var token =
        new OidcIdToken(
            "test-token",
            Instant.now(),
            Instant.now().plusSeconds(60),
            Map.of(
                "iss",
                ISSUER,
                "sub",
                "unverified-sub",
                "email",
                "unverified@example.edu",
                "email_verified",
                false));
    var user = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("ROLE_USER")), token);
    assertThrows(OAuth2AuthenticationException.class, () -> mapper.map(user));
    assertFalse(accounts.existsByEmail("unverified@example.edu"));
  }

  @Test
  void googleMapperLinksTrustedEmployee() {
    var employee = employees.saveAndFlush(new Employee("mapped@example.edu", outreachDepartment));
    var token =
        new OidcIdToken(
            "test-token",
            Instant.now(),
            Instant.now().plusSeconds(60),
            Map.of(
                "iss",
                ISSUER,
                "sub",
                "mapped-sub",
                "email",
                "mapped@example.edu",
                "email_verified",
                true));
    var principal =
        mapper.map(new DefaultOidcUser(List.of(new SimpleGrantedAuthority("ROLE_USER")), token));
    assertEquals(
        employee.getId(),
        accounts.findById(principal.accountId()).orElseThrow().getEmployee().getId());
  }

  @Test
  void wrongPasswordUsesCentralError() throws Exception {
    service.register("wrong@example.edu", "valid-password");
    mvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .param("email", "wrong@example.edu")
                .param("password", "incorrect"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
  }

  @Test
  void adminWithVerifiedOutreachMembershipAllowed() throws Exception {
    employees.saveAndFlush(new Employee("admin@example.edu", outreachDepartment));
    google("admin@example.edu", true);
    service.setPassword("admin@example.edu", "valid-password");
    mvc.perform(
            post("/api/placements")
                .contentType("application/json")
                .content(offerBody())
                .session(login("admin@example.edu", "valid-password"))
                .with(csrf()))
        .andExpect(status().isCreated());
  }

  @Test
  void changedPasswordRevokesExistingLocalSession() throws Exception {
    var session = linkedSession("password@example.edu");
    var account = accounts.findByEmail("password@example.edu").orElseThrow();
    account.setPasswordHash("invalidated");
    accounts.saveAndFlush(account);
    mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
  }

  @Test
  void directDatabaseRoleRevocationAlsoInvalidatesSession() throws Exception {
    var a = google("admin@example.edu", true);
    service.setPassword(a.getEmail(), "valid-password");
    var session = login(a.getEmail(), "valid-password");
    em.createNativeQuery("UPDATE accounts SET role='USER' WHERE id=:id")
        .setParameter("id", a.getId())
        .executeUpdate();
    em.clear();
    mvc.perform(get("/api/courses").session(session)).andExpect(status().isUnauthorized());
  }

  @Test
  void nullDepartmentAndMissingEmployeeFailClosed() throws Exception {
    var session = linkedSession("null-dept@example.edu");
    var employee = employees.findAllByEmailIgnoreCase("null-dept@example.edu").getFirst();
    employee.setDepartment(null);
    employees.saveAndFlush(employee);
    mvc.perform(
            post("/api/placements")
                .contentType("application/json")
                .content(offerBody())
                .session(session)
                .with(csrf()))
        .andExpect(status().isForbidden());
    var a = accounts.findByEmail("null-dept@example.edu").orElseThrow();
    a.setEmployee(null);
    accounts.saveAndFlush(a);
    employees.delete(employee);
    employees.flush();
    mvc.perform(
            post("/api/placements")
                .contentType("application/json")
                .content(offerBody())
                .session(session)
                .with(csrf()))
        .andExpect(status().isForbidden());
  }
}
