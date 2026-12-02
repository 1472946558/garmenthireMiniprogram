package com.garment.recruit;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class Fix01ProductionContractTest {
    @Test
    void commercialMigrationContainsOnlyReferenceData() throws Exception {
        String sql = resource("/db/migration/production/V1__commercial_schema.sql");
        assertTrue(sql.contains("INSERT INTO categories"));
        assertTrue(sql.contains("'招工'") && sql.contains("'出租/转让'") && sql.contains("'裁片外发'"));
        assertTrue(sql.contains("'寻找货源'") && sql.contains("'简历库'") && sql.contains("'商业推广'"));
        assertTrue(sql.contains("'测试站点',60,FALSE"));
        assertTrue(sql.contains("'测试站',10,FALSE"));
        assertFalse(sql.contains("dev-user"));
        assertFalse(sql.contains("招聘信息"));
        String sites = sql.substring(sql.indexOf("INSERT INTO sites"), sql.indexOf("INSERT INTO system_configs"));
        assertEquals(6, Pattern.compile("\\([0-9]+,NULL,1,'").matcher(sites).results().count());
        assertEquals(29, Pattern.compile("\\([0-9]+,[0-9]+,2,'").matcher(sites).results().count());
    }

    @Test
    void productionConfigRequiresExternalDatabaseCredentials() throws Exception {
        String yaml = resource("/application.yml");
        assertTrue(yaml.contains("url: ${MYSQL_URL}"));
        assertTrue(yaml.contains("username: ${MYSQL_USERNAME}"));
        assertTrue(yaml.contains("password: ${MYSQL_PASSWORD}"));
        assertFalse(yaml.contains("MYSQL_PASSWORD:garment_dev"));
    }

    @Test
    void applicationCodeDoesNotAllocateBusinessIdsWithMaxPlusOne() throws Exception {
        String post = file("src/main/java/com/garment/recruit/post/PostMutationController.java");
        String report = file("src/main/java/com/garment/recruit/social/FavoriteReportController.java");
        String pin = file("src/main/java/com/garment/recruit/pin/PinService.java");
        assertFalse((post + report + pin).matches("(?s).*MAX\\s*\\(\\s*id\\s*\\).*"));
    }

    private String resource(String path) throws Exception {
        try (var in = getClass().getResourceAsStream(path)) {
            assertNotNull(in, path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private String file(String path) throws Exception {
        return java.nio.file.Files.readString(java.nio.file.Path.of(path));
    }
}
