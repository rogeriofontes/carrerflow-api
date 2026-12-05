package com.careerflow.interfaces;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiStandardsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void everyErrorUsesTheSameBody() throws Exception {
        JsonNode unauthorized = call(get("/users/me"), null, null, 401);
        assertError(unauthorized, 401, "/users/me");

        String student = register();
        assertError(call(get("/users"), student, null, 403), 403, "/users");
        assertError(call(get("/job-applications/" + UUID.randomUUID()), student, null, 404), 404, null);

        JsonNode validation = call(post("/auth/register"), null, "{}", 400);
        assertError(validation, 400, "/auth/register");
        assertEquals("Validation failed", validation.get("message").asText());
        assertTrue(validation.get("fieldErrors").has("email"));

        assertError(call(get("/job-applications?status=NOPE"), student, null, 400), 400, null);
        assertError(call(get("/job-applications?sort=createdAt"), student, null, 400), 400, null);
        assertError(call(get("/notifications?sort=nope"), student, null, 400), 400, null);
    }

    @Test
    void listsArePaginatedWithAMaximumPageSize() throws Exception {
        String student = register();
        for (String path : new String[]{"/job-applications", "/interviews", "/resumes", "/notifications"}) {
            JsonNode page = call(get(path + "?size=1000"), student, null, 200);
            assertTrue(page.has("content"), path);
            assertEquals(100, page.get("size").asInt(), path);
        }
    }

    private static void assertError(JsonNode body, int status, String path) {
        assertEquals(status, body.get("status").asInt());
        assertTrue(body.hasNonNull("error"));
        assertTrue(body.hasNonNull("message"));
        assertTrue(body.hasNonNull("timestamp"));
        assertTrue(body.hasNonNull("path"));
        if (path != null) {
            assertTrue(body.get("path").asText().endsWith(path), body.toString());
        }
    }

    private String register() throws Exception {
        String body = "{\"acceptTerms\":true,\"name\":\"u\",\"email\":\"%s@test.com\",\"password\":\"password123\",\"role\":\"STUDENT\"}"
                .formatted(UUID.randomUUID());
        return call(post("/auth/register"), null, body, 201).get("accessToken").asText();
    }

    private JsonNode call(MockHttpServletRequestBuilder request, String token, String body, int expectedStatus)
            throws Exception {
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        var response = mockMvc.perform(request).andReturn().getResponse();
        assertEquals(expectedStatus, response.getStatus(), response.getContentAsString());
        return objectMapper.readTree(response.getContentAsString());
    }
}
