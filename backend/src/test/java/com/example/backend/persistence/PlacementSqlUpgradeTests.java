package com.example.backend.persistence;

import static org.junit.jupiter.api.Assertions.*;

import com.example.backend.entity.*;
import java.sql.*;
import java.util.UUID;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

class PlacementSqlUpgradeTests {
  @Test
  void upgradePreservesExistingDataValidatesOrmAndKeepsFixturesSeparate() throws Exception {
    String url = "jdbc:h2:mem:upgrade_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
    try (var c = DriverManager.getConnection(url, "sa", "");
        var statement = c.createStatement()) {
      // Representative pre-Phase-2 baseline; no production DB is accessed.
      statement.execute(
          "CREATE TABLE accounts(id BIGINT PRIMARY KEY,email VARCHAR(254),password_hash"
              + " VARCHAR(255),role VARCHAR(16))");
      statement.execute(
          "CREATE TABLE courses(id BIGINT PRIMARY KEY,course_code VARCHAR(30),name"
              + " VARCHAR(150),credits INTEGER,capacity INTEGER,schedule"
              + " VARCHAR(200),specialization VARCHAR(100))");
      statement.execute(
          "CREATE TABLE course_prerequisites(course_id BIGINT REFERENCES"
              + " courses(id),prerequisite_course_id BIGINT REFERENCES courses(id))");
      statement.execute(
          "INSERT INTO accounts VALUES(1,'existing@example.edu','synthetic-hash','USER')");
      statement.execute(
          "INSERT INTO courses VALUES(1,'OLD1','Existing 1',3,20,'Mon','Legacy"
              + " text'),(2,'OLD2','Existing 2',3,20,'Tue','Legacy text')");
      statement.execute("INSERT INTO course_prerequisites VALUES(2,1)");
      ScriptUtils.executeSqlScript(c, new FileSystemResource("sql/phase2-h2.sql"));
      statement.execute(
          "INSERT INTO departments(department_id,name,capacity) VALUES(1,'Existing"
              + " department',20)");
      statement.execute(
          "INSERT INTO employees(employee_id,email,department) VALUES(1,'existing@example.edu',1)");
      statement.execute(
          "UPDATE accounts SET"
              + " employee_id=1,google_issuer='https://accounts.google.com',google_subject='synthetic-sub',security_version=7"
              + " WHERE id=1");
      ScriptUtils.executeSqlScript(c, new FileSystemResource("sql/phase3/create_placement.sql"));
      ScriptUtils.executeSqlScript(c, new FileSystemResource("sql/phase3/alter_placement.sql"));
      // No implicit production/master fixtures. Alter script is safe to reapply.
      assertCount(statement, "organisations", 0);
      assertCount(statement, "placement", 0);
      ScriptUtils.executeSqlScript(c, new FileSystemResource("sql/phase3/alter_placement.sql"));
      assertThrows(
          org.springframework.jdbc.datasource.init.ScriptException.class,
          () ->
              ScriptUtils.executeSqlScript(
                  c, new FileSystemResource("sql/phase3/create_placement.sql")));
      try (var rs =
          statement.executeQuery(
              "SELECT"
                  + " a.email,a.password_hash,a.role,a.security_version,a.google_subject,a.employee_id,e.department"
                  + " FROM accounts a JOIN employees e ON a.employee_id=e.employee_id WHERE"
                  + " a.id=1")) {
        assertTrue(rs.next());
        assertEquals("existing@example.edu", rs.getString(1));
        assertEquals("synthetic-hash", rs.getString(2));
        assertEquals("USER", rs.getString(3));
        assertEquals(7, rs.getInt(4));
        assertEquals("synthetic-sub", rs.getString(5));
        assertEquals(1, rs.getInt(6));
        assertEquals(1, rs.getInt(7));
      }
      assertCount(statement, "courses", 2);
      assertCount(statement, "course_prerequisites", 1);
      assertCount(statement, "departments", 1);
      assertCount(statement, "employees", 1);
      try (var rs = statement.executeQuery("SELECT specialization FROM courses WHERE id=1")) {
        assertTrue(rs.next());
        assertEquals("Legacy text", rs.getString(1));
      }
      // Validate every new JPA mapping against the professor's SQL scripts, not generated DDL.
      var config =
          new Configuration()
              .setProperty("hibernate.connection.url", url)
              .setProperty("hibernate.connection.username", "sa")
              .setProperty("hibernate.connection.password", "")
              .setProperty("hibernate.hbm2ddl.auto", "validate");
      for (var type :
          new Class<?>[] {
            Organisation.class,
            Domain.class,
            Specialisation.class,
            Placement.class,
            PlacementFilter.class
          }) config.addAnnotatedClass(type);
      try (var factory = config.buildSessionFactory()) {
        assertTrue(factory.isOpen());
      }
      ScriptUtils.executeSqlScript(c, new ClassPathResource("sql/insert_placement_fixture.sql"));
      assertCount(statement, "organisations", 1);
      assertCount(statement, "placement", 2);
      assertCount(statement, "placement_filter", 3);
      assertConstraint(statement, "UPDATE placement SET intake=0");
      assertConstraint(
          statement, "INSERT INTO placement_filter(placement_id) SELECT id FROM placement");
      assertConstraint(
          statement,
          "INSERT INTO placement_filter(placement_id,domain) SELECT placement_id,domain FROM"
              + " placement_filter WHERE domain IS NOT NULL");
      assertConstraint(statement, "UPDATE placement SET organisation=-1");
      assertConstraint(statement, "DELETE FROM organisations");
      try (var rs =
          statement.executeQuery(
              "SELECT minimum_grade FROM placement WHERE profile='Fixture unrestricted'")) {
        assertTrue(rs.next());
        assertNull(rs.getBigDecimal(1));
      }
    }
  }

  @Test
  void alterRejectsInvalidExistingDataWithoutRepairingIt() throws Exception {
    try (var c = DriverManager.getConnection("jdbc:h2:mem:invalid_" + UUID.randomUUID(), "sa", "");
        var statement = c.createStatement()) {
      ScriptUtils.executeSqlScript(c, new FileSystemResource("sql/phase3/create_placement.sql"));
      statement.execute("INSERT INTO organisations(id,name) VALUES(1,'Existing master')");
      statement.execute(
          "INSERT INTO placement(organisation,profile,description,intake)"
              + " VALUES(1,'Existing','Invalid intake',0)");
      assertThrows(
          org.springframework.jdbc.datasource.init.ScriptException.class,
          () ->
              ScriptUtils.executeSqlScript(
                  c, new FileSystemResource("sql/phase3/alter_placement.sql")));
      assertCount(statement, "placement", 1);
      assertCount(statement, "organisations", 1);
      try (var rs = statement.executeQuery("SELECT intake FROM placement")) {
        assertTrue(rs.next());
        assertEquals(0, rs.getInt(1));
      }
    }
  }

  private void assertCount(Statement statement, String table, int count) throws SQLException {
    try (var rs = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
      assertTrue(rs.next());
      assertEquals(count, rs.getInt(1));
    }
  }

  private void assertConstraint(Statement statement, String sql) {
    SQLException ex = assertThrows(SQLException.class, () -> statement.execute(sql));
    assertTrue(ex.getSQLState().startsWith("23"), ex.getMessage());
  }
}
