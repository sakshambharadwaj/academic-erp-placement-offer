package com.example.backend.placement;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.backend.dto.*;
import com.example.backend.entity.*;
import com.example.backend.exception.PlacementInputException;
import com.example.backend.repository.*;
import com.example.backend.security.LocalAccountPrincipal;
import com.example.backend.service.*;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

// Deliberately NOT @Transactional: verify committed results and actual service rollback.
@SpringBootTest(
    properties = {
      "app.security.outreach-department-id=1",
      "spring.datasource.url=jdbc:h2:mem:placement-api-tests;DB_CLOSE_DELAY=-1"
    })
@AutoConfigureMockMvc
class PlacementApiTests {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired AccountRepository accounts;
  @Autowired EmployeeRepository employees;
  @Autowired DepartmentRepository departments;
  @Autowired OrganisationRepository organisations;
  @Autowired DomainRepository domains;
  @Autowired SpecialisationRepository specialisations;
  @MockitoSpyBean PlacementRepository placements;
  @Autowired AccountService accountService;
  @Autowired PlacementService service;
  @Autowired PlacementReferenceService options;
  @Autowired EntityManager em;
  @Autowired PlatformTransactionManager transactions;
  MockHttpSession session;
  Account employeeAccount;
  Long org;
  List<Long> ds, ss;

  TransactionTemplate tx() {
    return new TransactionTemplate(transactions);
  }

  @BeforeEach
  void setup() throws Exception {
    tx().executeWithoutResult(
            s -> {
              placements.deleteAll();
              placements.flush();
              accounts.deleteAll();
              accounts.flush();
              employees.deleteAll();
              employees.flush();
              departments.deleteAll();
              departments.flush();
              organisations.deleteAll();
              domains.deleteAll();
              specialisations.deleteAll();
              em.flush();
              em.createNativeQuery(
                      "ALTER TABLE departments ALTER COLUMN department_id RESTART WITH 1")
                  .executeUpdate();
              var dept = departments.saveAndFlush(new Department("Trusted Outreach", 10));
              employees.saveAndFlush(new Employee("outreach@example.edu", dept));
              employeeAccount =
                  accountService.synchronizeGoogleAccount(
                      "outreach@example.edu", "https://accounts.google.com", "outreach-sub", false);
              accountService.setPassword(employeeAccount.getEmail(), "test-password");
              org =
                  organisations
                      .saveAndFlush(new Organisation("API fixture org", "Synthetic address"))
                      .getId();
              ds =
                  domains
                      .saveAllAndFlush(
                          List.of(
                              new Domain("Computer Science", "2026", 20, "BTech"),
                              new Domain("Engineering", "2027", 30, "MTech")))
                      .stream()
                      .map(Domain::getId)
                      .toList();
              ss =
                  specialisations
                      .saveAllAndFlush(
                          List.of(
                              new Specialisation(
                                  "AI", "Artificial Intelligence", "Fixture", 2026, 20),
                              new Specialisation("SYS", "Systems", "Fixture", 2026, 20)))
                      .stream()
                      .map(Specialisation::getId)
                      .toList();
            });
    session = login(employeeAccount.getEmail());
  }

  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
  }

  MockHttpSession login(String email) throws Exception {
    return (MockHttpSession)
        mvc.perform(
                post("/api/auth/login")
                    .with(csrf())
                    .param("email", email)
                    .param("password", "test-password"))
            .andExpect(status().isOk())
            .andReturn()
            .getRequest()
            .getSession(false);
  }

  Map<String, Object> body() {
    var b = new LinkedHashMap<String, Object>();
    b.put("organisationId", org);
    b.put("profile", "Software Engineer");
    b.put("description", "Graduate opportunity");
    b.put("domainIds", List.of());
    b.put("specialisationIds", List.of());
    b.put("minimumGrade", null);
    b.put("maximumIntake", 10);
    return b;
  }

  org.springframework.test.web.servlet.ResultActions create(Map<String, Object> body)
      throws Exception {
    return mvc.perform(
        post("/api/placements")
            .session(session)
            .with(csrf())
            .contentType("application/json")
            .content(json.writeValueAsString(body)));
  }

  long filterCount() {
    return tx().execute(
            s ->
                ((Number)
                        em.createNativeQuery("SELECT COUNT(*) FROM placement_filter")
                            .getSingleResult())
                    .longValue());
  }

  void assertEmpty() {
    assertEquals(0, placements.count());
    assertEquals(0, filterCount());
  }

  static Stream<Arguments> combinations() {
    return java.util.stream.IntStream.rangeClosed(0, 2)
        .boxed()
        .flatMap(
            d -> java.util.stream.IntStream.rangeClosed(0, 2).mapToObj(s -> Arguments.of(d, s)));
  }

  @Test
  void listReturnsEmptyThenCommittedOffersInIdOrder() throws Exception {
    mvc.perform(get("/api/placements").session(session))
        .andExpect(status().isOk()).andExpect(content().json("[]"));
    var first = create(body()).andExpect(status().isCreated()).andReturn();
    var restricted = body();
    restricted.put("domainIds", ds);
    restricted.put("specialisationIds", ss);
    restricted.put("minimumGrade", new BigDecimal("7.123456"));
    var second = create(restricted).andExpect(status().isCreated()).andReturn();
    String expected = "[" + first.getResponse().getContentAsString() + ","
        + second.getResponse().getContentAsString() + "]";
    mvc.perform(get("/api/placements").session(session))
        .andExpect(status().isOk()).andExpect(content().json(expected))
        .andExpect(jsonPath("$[0].id").value(json.readTree(first.getResponse().getContentAsString()).get("id").asLong()))
        .andExpect(jsonPath("$[1].domains.length()").value(2));
    assertEquals(2, placements.count());
    assertEquals(4, filterCount());
  }

  @ParameterizedTest
  @MethodSource("combinations")
  void createReadAndPersistNineCombinations(int d, int s) throws Exception {
    var b = body();
    b.put("domainIds", ds.subList(0, d));
    b.put("specialisationIds", ss.subList(0, s));
    var result =
        create(b)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.organisation.id").value(org))
            .andExpect(jsonPath("$.maximumIntake").value(10))
            .andExpect(jsonPath("$.domains.length()").value(d))
            .andExpect(jsonPath("$.specialisations.length()").value(s))
            .andReturn();
    var parsed = json.readTree(result.getResponse().getContentAsString());
    long id = parsed.get("id").asLong();
    String location = "/api/placements/" + id;
    assertEquals(location, result.getResponse().getHeader("Location"));
    assertTrue(parsed.has("minimumGrade"));
    assertTrue(parsed.get("minimumGrade").isNull());
    mvc.perform(get(location).session(session))
        .andExpect(status().isOk())
        .andExpect(content().json(result.getResponse().getContentAsString()));
    assertEquals(1, placements.count());
    assertEquals(d + s, filterCount());
    assertEquals(1, organisations.count());
    assertEquals(2, domains.count());
    assertEquals(2, specialisations.count());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "organisationId",
        "profile",
        "description",
        "domainIds",
        "specialisationIds",
        "maximumIntake"
      })
  void missingRequiredFields(String field) throws Exception {
    var b = body();
    b.remove(field);
    create(b)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.fieldErrors['" + field + "']").exists());
    assertEmpty();
  }

  static Stream<Arguments> invalidFields() {
    return Stream.of(
        Arguments.of("organisationId", 0),
        Arguments.of("organisationId", -1),
        Arguments.of("organisationId", null),
        Arguments.of("profile", null),
        Arguments.of("profile", ""),
        Arguments.of("profile", "   "),
        Arguments.of("profile", "x".repeat(151)),
        Arguments.of("description", null),
        Arguments.of("description", " "),
        Arguments.of("description", "x".repeat(5001)),
        Arguments.of("domainIds", null),
        Arguments.of("specialisationIds", null),
        Arguments.of("domainIds", Arrays.asList((Long) null)),
        Arguments.of("specialisationIds", List.of(0)),
        Arguments.of("domainIds", List.of(-1)),
        Arguments.of("maximumIntake", null),
        Arguments.of("maximumIntake", 0),
        Arguments.of("maximumIntake", -1),
        Arguments.of("minimumGrade", new BigDecimal("1.1234567")),
        Arguments.of("minimumGrade", new BigDecimal("12345678901234")));
  }

  @ParameterizedTest
  @MethodSource("invalidFields")
  void invalidValues(String field, Object value) throws Exception {
    var b = body();
    b.put(field, value);
    create(b)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.fieldErrors").isMap());
    assertEmpty();
  }

  static Stream<Arguments> malformedFields() {
    return Stream.of(
        Arguments.of("organisationId", "1"),
        Arguments.of("organisationId", 1.1),
        Arguments.of("organisationId", new BigDecimal("9223372036854775808")),
        Arguments.of("domainIds", 1),
        Arguments.of("domainIds", "[]"),
        Arguments.of("domainIds", Map.of()),
        Arguments.of("domainIds", List.of("1")),
        Arguments.of("domainIds", List.of(1.1)),
        Arguments.of("specialisationIds", false),
        Arguments.of("maximumIntake", 1.1),
        Arguments.of("maximumIntake", 1.0),
        Arguments.of("maximumIntake", 2147483648L),
        Arguments.of("maximumIntake", "10"),
        Arguments.of("maximumIntake", true),
        Arguments.of("minimumGrade", "7.5"),
        Arguments.of("minimumGrade", "NaN"),
        Arguments.of("minimumGrade", false),
        Arguments.of("minimumGrade", List.of(1)),
        Arguments.of("minimumGrade", new BigDecimal("1E+2")),
        Arguments.of("profile", 123),
        Arguments.of("description", false),
        Arguments.of("role", "ADMIN"),
        Arguments.of("employeeId", 1),
        Arguments.of("createdBy", 1),
        Arguments.of("departmentId", 1));
  }

  @ParameterizedTest
  @MethodSource("malformedFields")
  void rejectCoercionAndIdentityInjection(String field, Object value) throws Exception {
    var b = body();
    b.put(field, value);
    create(b)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    assertEmpty();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "{",
        "[]",
        "null",
        "",
        "{\"maximumIntake\":NaN}",
        "{\"maximumIntake\":1,\"maximumIntake\":2}"
      })
  void malformedJson(String payload) throws Exception {
    mvc.perform(
            post("/api/placements")
                .session(session)
                .with(csrf())
                .contentType("application/json")
                .content(payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    assertEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"organisationId", "domainIds", "specialisationIds"})
  void missingReference(String field) throws Exception {
    var b = body();
    b.put(field, field.equals("organisationId") ? Long.MAX_VALUE : List.of(Long.MAX_VALUE));
    create(b)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_REFERENCE"))
        .andExpect(jsonPath("$.fieldErrors['" + field + "']").exists());
    assertEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"domainIds", "specialisationIds"})
  void duplicateIds(String field) throws Exception {
    var b = body();
    long id = field.equals("domainIds") ? ds.getFirst() : ss.getFirst();
    b.put(field, List.of(id, id));
    create(b)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    assertEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"1234567890123.123456", "-1234567890123.123456", "0", "7.123456"})
  void gradeBoundaries(String grade) throws Exception {
    var b = body();
    b.put("minimumGrade", new BigDecimal(grade));
    var result = create(b).andExpect(status().isCreated()).andReturn();
    long id = json.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    tx().executeWithoutResult(
            s ->
                assertEquals(
                    0,
                    new BigDecimal(grade)
                        .compareTo(placements.findById(id).orElseThrow().getMinimumGrade())));
  }

  @ParameterizedTest
  @ValueSource(ints = {1, Integer.MAX_VALUE})
  void intakeBoundariesAndTextLimits(int intake) throws Exception {
    var b = body();
    b.put("maximumIntake", intake);
    b.put("profile", "x".repeat(150));
    b.put("description", "x".repeat(5000));
    b.remove("minimumGrade");
    create(b).andExpect(status().isCreated()).andExpect(jsonPath("$.maximumIntake").value(intake));
  }

  @Test
  void optionsUseActualMasterFields() throws Exception {
    mvc.perform(get("/api/placement-options/organisations").session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(org))
        .andExpect(jsonPath("$[0].name").value("API fixture org"));
    mvc.perform(get("/api/placement-options/domains").session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].label").value("Computer Science · 2026 · BTech"));
    mvc.perform(get("/api/placement-options/specialisations").session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].code").value("AI"))
        .andExpect(jsonPath("$[0].name").value("Artificial Intelligence"));
  }

  @Test
  void detailErrorsAreSanitized() throws Exception {
    mvc.perform(get("/api/placements/999999").session(session))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("PLACEMENT_NOT_FOUND"));
    for (String id : List.of("0", "-1", "abc", "9223372036854775808"))
      mvc.perform(get("/api/placements/" + id).session(session)).andExpect(status().isBadRequest());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/api/placements",
        "/api/placements/1",
        "/api/placement-options/organisations",
        "/api/placement-options/domains",
        "/api/placement-options/specialisations"
      })
  void protectedReadsCheckCurrentMembership(String path) throws Exception {
    mvc.perform(get(path)).andExpect(status().isUnauthorized());
    mvc.perform(get(path).with(user("ordinary").roles("USER"))).andExpect(status().isForbidden());
    mvc.perform(get(path).with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
    tx().executeWithoutResult(
            s -> {
              var a = accounts.findById(employeeAccount.getId()).orElseThrow();
              a.setEmployee(null);
              accounts.saveAndFlush(a);
            });
    mvc.perform(get(path).session(session))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void mutationAuthorizationAndCsrf() throws Exception {
    String body = json.writeValueAsString(body());
    mvc.perform(post("/api/placements").with(csrf()).contentType("application/json").content(body))
        .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/placements")
                .with(user("admin").roles("ADMIN"))
                .with(csrf())
                .contentType("application/json")
                .content(body))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/placements").session(session).contentType("application/json").content(body))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
    mvc.perform(
            post("/api/placements")
                .session(session)
                .with(csrf().useInvalidToken())
                .contentType("application/json")
                .content(body))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
    assertEmpty();
  }

  @Test
  void directServiceCallsCannotBypassSecurityOrValidation() {
    var request =
        new PlacementCreateRequest(org, "Engineer", "Description", List.of(), List.of(), null, 1);
    assertThrows(AccessDeniedException.class, () -> service.list());
    assertThrows(AccessDeniedException.class, () -> service.create(request));
    var principal = new LocalAccountPrincipal(employeeAccount);
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    assertThrows(
        PlacementInputException.class,
        () ->
            service.create(
                new PlacementCreateRequest(
                    org, " ", "Description", List.of(), List.of(), null, 1)));
    assertNotNull(service.create(request).id());
    tx().executeWithoutResult(
            s -> {
              var a = accounts.findById(employeeAccount.getId()).orElseThrow();
              a.setEmployee(null);
              accounts.saveAndFlush(a);
            });
    assertThrows(AccessDeniedException.class, () -> service.list());
    assertThrows(AccessDeniedException.class, () -> service.create(request));
    assertThrows(AccessDeniedException.class, () -> options.domains());
  }

  @ParameterizedTest
  @ValueSource(strings = {"database", "unexpected"})
  void writesRollbackWhenPersistenceFails(String failure) throws Exception {
    doAnswer(
            invocation -> {
              Placement p = invocation.getArgument(0);
              em.persist(p);
              em.flush();
              if (failure.equals("database")) {
                // A real database constraint failure after the offer and valid filters were
                // inserted.
                em.createNativeQuery(
                        "INSERT INTO placement_filter(placement_id,domain) VALUES (:p,:d)")
                    .setParameter("p", p.getId())
                    .setParameter("d", ds.getFirst())
                    .executeUpdate();
              }
              throw new IllegalStateException("synthetic internal details must not leak");
            })
        .when(placements)
        .saveAndFlush(any(Placement.class));
    var b = body();
    b.put("domainIds", List.of(ds.getFirst()));
    b.put("specialisationIds", List.of(ss.getFirst()));
    var response =
        create(b)
            .andExpect(status().is(failure.equals("database") ? 409 : 500))
            .andExpect(
                jsonPath("$.code")
                    .value(failure.equals("database") ? "DATA_CONFLICT" : "INTERNAL_ERROR"))
            .andReturn();
    assertFalse(response.getResponse().getContentAsString().contains("synthetic internal"));
    assertEmpty();
    assertEquals(1, organisations.count());
  }

  @Test
  void trailingJsonIsMalformed() throws Exception {
    mvc.perform(
            post("/api/placements")
                .session(session)
                .with(csrf())
                .contentType("application/json")
                .content(json.writeValueAsString(body()) + " {}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    assertEmpty();
  }

  @Test
  void trimsTextAndReturnsDeterministicSelections() throws Exception {
    var b = body();
    b.put("profile", "  Engineer  ");
    b.put("description", "  Graduate opportunity  ");
    b.put("domainIds", List.of(ds.getLast(), ds.getFirst()));
    create(b)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.profile").value("Engineer"))
        .andExpect(jsonPath("$.description").value("Graduate opportunity"))
        .andExpect(jsonPath("$.domains[0].id").value(ds.getFirst()));
  }

  @Test
  void emptyLookupsAndDomainFallbackLabels() throws Exception {
    tx().executeWithoutResult(
            s -> {
              domains.deleteAll();
              specialisations.deleteAll();
              organisations.deleteAll();
            });
    for (String path : List.of("organisations", "domains", "specialisations"))
      mvc.perform(get("/api/placement-options/" + path).session(session))
          .andExpect(status().isOk())
          .andExpect(content().json("[]"));
    Long id = domains.saveAndFlush(new Domain(null, null, null, null)).getId();
    mvc.perform(get("/api/placement-options/domains").session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].label").value("Domain #" + id));
  }
}
