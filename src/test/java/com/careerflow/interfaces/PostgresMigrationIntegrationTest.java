package com.careerflow.interfaces;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Runs every Flyway migration on a real PostgreSQL and validates the JPA mapping against it. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect"
})
class PostgresMigrationIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private com.careerflow.domain.repositories.JobApplicationRepository jobApplicationRepository;

    @Test
    void monthlyAggregationQueriesRunOnPostgres() {
        java.time.LocalDate from = java.time.LocalDate.of(2000, 1, 1);
        java.time.LocalDate to = java.time.LocalDate.of(2100, 1, 1);
        jobApplicationRepository.countMonthlyByStatus(from, to);
        jobApplicationRepository.countMonthlyByStatusForInstitution(from, to, java.util.UUID.randomUUID());
    }

    @Test
    void migrationsApplyAndCoreFlowWorksOnPostgres() throws Exception {
        Integer failed = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM flyway_schema_history WHERE NOT success", Integer.class);
        assertEquals(0, failed);
        assertTrue(jdbcTemplate.queryForObject("SELECT count(*) FROM flyway_schema_history", Integer.class) >= 17);

        String body = "{\"acceptTerms\":true,\"name\":\"u\",\"email\":\"%s@test.com\",\"password\":\"password123\"}"
                .formatted(UUID.randomUUID());
        String response = mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(response).get("accessToken").asText();
        int status = mockMvc.perform(get("/notifications").header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getStatus();
        assertEquals(200, status);
    }
}
