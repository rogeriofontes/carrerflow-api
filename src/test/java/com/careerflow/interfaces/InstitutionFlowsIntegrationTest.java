package com.careerflow.interfaces;

import com.careerflow.domain.repositories.UserRepository;
import com.careerflow.domain.valueobjects.Role;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InstitutionFlowsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Test
    void studentsJoinByInviteCodeAndInstitutionSeesOnlyItsStudents() throws Exception {
        String institution = institutionToken();
        JsonNode created = call(post("/institutions"), institution, "{\"name\":\"UFU\"}", 201);
        String institutionId = created.get("id").asText();
        String inviteCode = created.get("inviteCode").asText();
        assertEquals(8, inviteCode.length());

        String linked = token("STUDENT");
        String linkedProfile = call(post("/students"), linked, profile(), 201).get("id").asText();
        String other = token("STUDENT");
        String otherProfile = call(post("/students"), other, profile(), 201).get("id").asText();

        call(post("/students/me/institution"), other, "{\"inviteCode\":\"WRONG123\"}", 404);
        JsonNode joined = call(post("/students/me/institution"), linked,
                "{\"inviteCode\":\"" + inviteCode.toLowerCase() + "\"}", 200);
        assertEquals(institutionId, joined.get("institutionId").asText());

        assertEquals(1, call(get("/institutions/me/students"), institution, null, 200).get("totalElements").asInt());
        assertEquals(1, call(get("/students"), institution, null, 200).get("totalElements").asInt());
        call(get("/students/" + linkedProfile), institution, null, 200);
        call(get("/students/" + otherProfile), institution, null, 403);

        JsonNode dashboard = call(get("/analytics/dashboard"), institution, null, 200);
        assertEquals(institutionId, dashboard.get("institutionId").asText());
        assertEquals(1, dashboard.get("totalStudents").asInt());
        assertTrue(dashboard.get("applicationsByStatus").has("OFFER"));

        JsonNode publicView = call(get("/institutions/" + institutionId), other, null, 200);
        assertTrue(publicView.get("inviteCode").isNull());
        assertEquals(1, publicView.get("studentCount").asInt());

        String newCode = call(post("/institutions/me/invite-code"), institution, null, 200).get("inviteCode").asText();
        call(post("/students/me/institution"), other, "{\"inviteCode\":\"" + inviteCode + "\"}", 404);
        call(post("/students/me/institution"), other, "{\"inviteCode\":\"" + newCode + "\"}", 200);

        call(delete("/institutions/me/students/" + linkedProfile), institution, null, 204);
        call(delete("/students/me/institution"), other, null, 200);
        assertEquals(0, call(get("/institutions/me/students"), institution, null, 200).get("totalElements").asInt());
    }

    @Test
    void onlyInstitutionUsersCreateInstitutions() throws Exception {
        call(post("/institutions"), token("STUDENT"), "{\"name\":\"X\"}", 403);
        call(post("/institutions"), token("COMPANY"), "{\"name\":\"X\"}", 403);
    }

    private String institutionToken() throws Exception {
        JsonNode auth = register("STUDENT");
        var user = userRepository.findById(UUID.fromString(auth.get("user").get("id").asText())).orElseThrow();
        user.setRole(Role.INSTITUTION);
        userRepository.save(user);
        return auth.get("accessToken").asText();
    }

    private static String profile() {
        return "{\"course\":\"ES\",\"institution\":\"UFU\",\"skills\":[\"Java\"]}";
    }

    private String token(String role) throws Exception {
        return register(role).get("accessToken").asText();
    }

    private JsonNode register(String role) throws Exception {
        String body = "{\"acceptTerms\":true,\"name\":\"u\",\"email\":\"%s@test.com\",\"password\":\"password123\",\"role\":\"%s\"}"
                .formatted(UUID.randomUUID(), role);
        String response = mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response);
    }

    private JsonNode call(MockHttpServletRequestBuilder request, String token, String body, int expectedStatus)
            throws Exception {
        request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        var response = mockMvc.perform(request).andReturn().getResponse();
        assertEquals(expectedStatus, response.getStatus(), response.getContentAsString());
        String content = response.getContentAsString();
        return content.isEmpty() ? objectMapper.nullNode() : objectMapper.readTree(content);
    }
}
