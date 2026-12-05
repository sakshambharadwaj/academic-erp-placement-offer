package com.example.backend.persistence;

import static org.junit.jupiter.api.Assertions.*;

import com.example.backend.entity.*;
import com.example.backend.repository.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.validation.ConstraintViolationException;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@DataJpaTest
class PlacementPersistenceTests {
  @Autowired EntityManager em;
  @Autowired PlacementRepository placements;
  @Autowired OrganisationRepository organisations;
  @Autowired DomainRepository domains;
  @Autowired SpecialisationRepository specialisations;
  Organisation organisation;
  List<Domain> domainList;
  List<Specialisation> specialisationList;

  @BeforeEach
  void fixture() {
    organisation = organisations.saveAndFlush(new Organisation("Authoritative Org", "Address"));
    domainList =
        domains.saveAllAndFlush(
            List.of(new Domain("A", "2026", 30, "Q"), new Domain("B", "2026", 40, "Q")));
    specialisationList =
        specialisations.saveAllAndFlush(
            List.of(
                new Specialisation("A", "A", "Description", 2026, 20),
                new Specialisation("B", "B", "Description", 2026, 30)));
  }

  static Stream<Arguments> selectionCases() {
    return java.util.stream.IntStream.rangeClosed(0, 2)
        .boxed()
        .flatMap(
            d ->
                java.util.stream.IntStream.rangeClosed(0, 2)
                    .boxed()
                    .flatMap(s -> Stream.of(Arguments.of(d, s, false), Arguments.of(d, s, true))));
  }

  Placement offer(Integer intake, BigDecimal grade) {
    return new Placement(organisation, "Engineer", "Job description", intake, grade);
  }

  @ParameterizedTest(name = "domains={0}, specialisations={1}, grade present={2}")
  @MethodSource("selectionCases")
  void roundTripsAllNineCombinationsWithAndWithoutGrade(
      int domainCount, int specialisationCount, boolean gradePresent) {
    var p = offer(10, gradePresent ? new BigDecimal("7.123456") : null);
    domainList.stream().limit(domainCount).forEach(p::addDomain);
    specialisationList.stream().limit(specialisationCount).forEach(p::addSpecialisation);
    placements.saveAndFlush(p);
    Long id = p.getId();
    em.clear();
    var stored = placements.findById(id).orElseThrow();
    assertEquals(organisation.getId(), stored.getOrganisation().getId());
    assertEquals("Engineer", stored.getProfile());
    assertEquals("Job description", stored.getDescription());
    assertEquals(10, stored.getIntake());
    assertEquals(domainCount + specialisationCount, stored.getFilters().size());
    assertEquals(
        domainList.stream().limit(domainCount).map(Domain::getId).sorted().toList(),
        stored.getEligibleDomains().stream().map(Domain::getId).sorted().toList());
    assertEquals(
        specialisationList.stream()
            .limit(specialisationCount)
            .map(Specialisation::getId)
            .sorted()
            .toList(),
        stored.getEligibleSpecialisations().stream().map(Specialisation::getId).sorted().toList());
    if (gradePresent) assertEquals(new BigDecimal("7.123456"), stored.getMinimumGrade());
    else assertNull(stored.getMinimumGrade());
    assertEquals(1, organisations.count());
    assertEquals(2, domains.count());
    assertEquals(2, specialisations.count());
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(ints = {0, -1})
  void intakeRequiredAndPositive(Integer intake) {
    assertThrows(
        ConstraintViolationException.class, () -> placements.saveAndFlush(offer(intake, null)));
  }

  @ParameterizedTest
  @ValueSource(strings = {"-12.125", "1234567890123.123456", "0"})
  void noInventedGradeRange(String value) {
    var p = placements.saveAndFlush(offer(1, new BigDecimal(value)));
    em.clear();
    assertEquals(
        0,
        new BigDecimal(value)
            .compareTo(placements.findById(p.getId()).orElseThrow().getMinimumGrade()));
  }

  @ParameterizedTest
  @ValueSource(strings = {"1.1234567", "12345678901234"})
  void excessGradePrecisionRejectedRatherThanRounded(String value) {
    assertThrows(
        ConstraintViolationException.class,
        () -> placements.saveAndFlush(offer(1, new BigDecimal(value))));
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void duplicateSelectionRejected(boolean domain) {
    var p = offer(1, null);
    if (domain) {
      p.addDomain(domainList.getFirst());
      p.addDomain(domainList.getFirst());
    } else {
      p.addSpecialisation(specialisationList.getFirst());
      p.addSpecialisation(specialisationList.getFirst());
    }
    assertThrows(
        org.springframework.dao.DataIntegrityViolationException.class,
        () -> placements.saveAndFlush(p));
  }

  @Test
  void sameSelectionsAllowedOnDifferentOffers() {
    for (int i = 0; i < 2; i++) {
      var p = offer(1, null);
      p.addDomain(domainList.getFirst());
      p.addSpecialisation(specialisationList.getFirst());
      placements.saveAndFlush(p);
    }
    assertEquals(2, placements.count());
  }

  @Test
  void removingOfferAndFiltersPreservesMasters() {
    var p = offer(2, null);
    p.addDomain(domainList.getFirst());
    p.addSpecialisation(specialisationList.getFirst());
    placements.saveAndFlush(p);
    em.clear();
    p = placements.findById(p.getId()).orElseThrow();
    p.clearFilters();
    placements.flush();
    em.clear();
    assertEquals(0, placements.findById(p.getId()).orElseThrow().getFilters().size());
    p = placements.findById(p.getId()).orElseThrow();
    p.addDomain(domainList.getFirst());
    placements.saveAndFlush(p);
    placements.delete(p);
    placements.flush();
    assertEquals(
        0,
        ((Number) em.createNativeQuery("SELECT COUNT(*) FROM placement_filter").getSingleResult())
            .intValue());
    assertEquals(1, organisations.count());
    assertEquals(2, domains.count());
    assertEquals(2, specialisations.count());
  }

  @Test
  void newMasterRecordsDoNotChangeUnrestrictedOffer() {
    var p = placements.saveAndFlush(offer(1, null));
    domains.saveAndFlush(new Domain("C", "2027", 10, "Q"));
    specialisations.saveAndFlush(new Specialisation("C", "C", null, null, null));
    em.clear();
    var stored = placements.findById(p.getId()).orElseThrow();
    assertTrue(stored.getEligibleDomains().isEmpty());
    assertTrue(stored.getEligibleSpecialisations().isEmpty());
  }

  @Test
  void noImplicitOrganisationCreation() {
    assertThrows(
        RuntimeException.class,
        () ->
            placements.saveAndFlush(
                new Placement(
                    new Organisation("Unapproved", "Address"),
                    "Engineer",
                    "Description",
                    1,
                    null)));
  }

  @Test
  void requiredOrganisation() {
    assertThrows(
        ConstraintViolationException.class,
        () -> placements.saveAndFlush(new Placement(null, "Engineer", "Description", 1, null)));
  }

  @Test
  void sameOrganisationNameIsNotBusinessUnique() {
    organisations.saveAndFlush(new Organisation("Authoritative Org", "Different address"));
    assertEquals(2, organisations.count());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "both_null",
        "both_present",
        "duplicate_domain",
        "duplicate_specialisation",
        "unknown_placement",
        "unknown_domain",
        "unknown_specialisation",
        "unknown_organisation",
        "delete_organisation",
        "delete_domain",
        "delete_specialisation",
        "zero_intake",
        "negative_intake",
        "null_intake",
        "null_organisation",
        "duplicate_code",
        "null_code"
      })
  void databaseConstraintsRejectInvalidSql(String scenario) {
    var p = offer(2, null);
    p.addDomain(domainList.getFirst());
    p.addSpecialisation(specialisationList.getFirst());
    placements.saveAndFlush(p);
    long pid = p.getId(),
        did = domainList.getFirst().getId(),
        sid = specialisationList.getFirst().getId();
    String sql =
        switch (scenario) {
          case "both_null" -> "INSERT INTO placement_filter(placement_id) VALUES (" + pid + ")";
          case "both_present" ->
              "INSERT INTO placement_filter(placement_id,domain,specialisation) VALUES ("
                  + pid
                  + ","
                  + did
                  + ","
                  + sid
                  + ")";
          case "duplicate_domain" ->
              "INSERT INTO placement_filter(placement_id,domain) VALUES (" + pid + "," + did + ")";
          case "duplicate_specialisation" ->
              "INSERT INTO placement_filter(placement_id,specialisation) VALUES ("
                  + pid
                  + ","
                  + sid
                  + ")";
          case "unknown_placement" ->
              "INSERT INTO placement_filter(placement_id,domain) VALUES (-1," + did + ")";
          case "unknown_domain" ->
              "INSERT INTO placement_filter(placement_id,domain) VALUES (" + pid + ",-1)";
          case "unknown_specialisation" ->
              "INSERT INTO placement_filter(placement_id,specialisation) VALUES (" + pid + ",-1)";
          case "unknown_organisation" -> "UPDATE placement SET organisation=-1 WHERE id=" + pid;
          case "delete_organisation" ->
              "DELETE FROM organisations WHERE id=" + organisation.getId();
          case "delete_domain" -> "DELETE FROM domains WHERE domain_id=" + did;
          case "delete_specialisation" ->
              "DELETE FROM specialisation WHERE specialisation_id=" + sid;
          case "zero_intake" -> "UPDATE placement SET intake=0 WHERE id=" + pid;
          case "negative_intake" -> "UPDATE placement SET intake=-1 WHERE id=" + pid;
          case "null_intake" -> "UPDATE placement SET intake=NULL WHERE id=" + pid;
          case "null_organisation" -> "UPDATE placement SET organisation=NULL WHERE id=" + pid;
          case "duplicate_code" -> "INSERT INTO specialisation(code) VALUES ('A')";
          case "null_code" -> "INSERT INTO specialisation(code) VALUES (NULL)";
          default -> throw new IllegalArgumentException(scenario);
        };
    assertThrows(PersistenceException.class, () -> em.createNativeQuery(sql).executeUpdate());
  }
}
