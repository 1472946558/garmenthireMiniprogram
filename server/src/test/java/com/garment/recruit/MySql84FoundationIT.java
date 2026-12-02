package com.garment.recruit;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.DriverManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers(disabledWithoutDocker = true)
class MySql84FoundationIT {
    @Container
    static final MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("garment_recruit")
            .withUsername("garment")
            .withPassword("local-test-only");

    @Test
    void mysql84ConnectsAndProductionFlywayHasNoPostsOrUsers() throws Exception {
        Flyway.configure().dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword()).locations("classpath:db/migration/production").load().migrate();
        try (var connection = DriverManager.getConnection(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword()); var statement = connection.createStatement(); var rs = statement.executeQuery("SELECT VERSION()")) {
            assertEquals(true, rs.next());
            System.out.println("MySQL version=" + rs.getString(1));
        }
        try (var connection = DriverManager.getConnection(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword()); var statement = connection.createStatement()) {
            try (var rs = statement.executeQuery("SELECT COUNT(*) FROM posts")) { assertTrue(rs.next()); assertEquals(0, rs.getInt(1)); }
            try (var rs = statement.executeQuery("SELECT COUNT(*) FROM users")) { assertTrue(rs.next()); assertEquals(0, rs.getInt(1)); }
            try (var rs = statement.executeQuery("SELECT COUNT(*) FROM sites WHERE level=1")) { assertTrue(rs.next()); assertEquals(6, rs.getInt(1)); }
            try (var rs = statement.executeQuery("SELECT COUNT(*) FROM sites WHERE level=2")) { assertTrue(rs.next()); assertEquals(29, rs.getInt(1)); }
            try (var rs = statement.executeQuery("SELECT COUNT(*) FROM categories")) { assertTrue(rs.next()); assertEquals(6, rs.getInt(1)); }
        }
    }
}
