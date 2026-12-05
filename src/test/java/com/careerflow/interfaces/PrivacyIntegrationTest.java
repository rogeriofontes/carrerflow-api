package com.careerflow.interfaces;

import com.careerflow.application.gateways.EmailGateway;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PrivacyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private EmailGateway emailGateway;

    @Test
    void registrationRequiresConsentAndRecordsTheVersion() throws Exception {
        String noConsent = "{\"name\":\"u\",\"email\":\"%s@test.com\",\"password\":\"password123\"}"
                .formatted(UUID.randomUUID());
        JsonNode error = call(post("/auth/register"), null, noConsent, 400);
        assertTrue(error.get("fieldErrors").has("acceptTerms"));

        String token = register(UUID.randomUUID() + "@test.com", "STUDENT").get("accessToken").asText();
        JsonNode consent = call(get("/users/me/consent"), token, null, 200);
        assertEquals("1.0", consent.get("acceptedVersion").asText());
        assertTrue(consent.get("upToDate").asBoolean());
        assertTrue(call(post("/users/me/consent"), token, null, 200).get("upToDate").asBoolean());
    }

    @Test
    void exportReturnsOwnDataAndDeletionAnonymizesTheAccount() throws Exception {
        String company = register(UUID.randomUUID() + "@test.com", "COMPANY").get("accessToken").asText();
        String companyId = call(post("/companies"), company, "{\"name\":\"ACME\",\"segment\":\"Tech\"}", 201)
                .get("id").asText();
        String postingId = call(post("/job-postings"), company, """
                {"title":"Dev Jr","description":"d","workMode":"REMOTE","employmentType":"FULL_TIME",
                 "companyId":"%s","skills":["Java"]}
                """.formatted(companyId), 201).get("id").asText();

        String email = UUID.randomUUID() + "@test.com";
        String student = register(email, "STUDENT").get("accessToken").asText();
        call(post("/students"), student, "{\"course\":\"CS\",\"institution\":\"U\",\"skills\":[\"Java\"]}", 201);
        call(post("/resumes"), student, "{\"title\":\"CV\",\"contentUrl\":\"https://cv.example/me.pdf\"}", 201);
        String applicationId = call(post("/job-applications"), student,
                "{\"jobPostingId\":\"" + postingId + "\",\"notes\":\"meu telefone 9999\"}", 201).get("id").asText();

        JsonNode export = call(get("/users/me/export"), student, null, 200);
        assertEquals(email, export.get("account").get("email").asText());
        assertEquals("CS", export.get("studentProfile").get("course").asText());
        assertEquals(1, export.get("resumes").size());
        assertEquals(1, export.get("jobApplications").size());

        call(delete("/users/me"), student, "{\"currentPassword\":\"wrong-pass\"}", 400);
        call(delete("/users/me"), student, "{\"currentPassword\":\"password123\"}", 204);

        call(get("/users/me"), student, null, 401);
        call(post("/auth/login"), null, "{\"email\":\"" + email + "\",\"password\":\"password123\"}", 401);

        JsonNode application = call(get("/job-applications/" + applicationId), company, null, 200);
        assertTrue(application.get("notes").isNull(), application.toString());
        JsonNode candidates = call(get("/job-postings/" + postingId + "/applications"), company, null, 200);
        String candidatesBody = candidates.toString();
        assertFalse(candidatesBody.contains(email), candidatesBody);
        assertFalse(candidatesBody.contains("cv.example"), candidatesBody);

        String notifications = call(get("/notifications"), company, null, 200).toString();
        assertTrue(notifications.contains("removido se candidatou"), notifications);
        call(post("/job-applications"), register(UUID.randomUUID() + "@test.com", "STUDENT").get("accessToken").asText(),
                "{\"jobPostingId\":\"" + postingId + "\"}", 201);

        register(email, "STUDENT");
    }

    @Test
    void deletingACompanyOwnerClosesItsVacancies() throws Exception {
        String company = register(UUID.randomUUID() + "@test.com", "COMPANY").get("accessToken").asText();
        String companyId = call(post("/companies"), company, "{\"name\":\"ACME\",\"segment\":\"Tech\"}", 201)
                .get("id").asText();
        String postingId = call(post("/job-postings"), company, """
                {"title":"Dev Jr","description":"d","workMode":"REMOTE","employmentType":"FULL_TIME",
                 "companyId":"%s","skills":["Java"]}
                """.formatted(companyId), 201).get("id").asText();
        call(delete("/users/me"), company, "{\"currentPassword\":\"password123\"}", 204);
        String student = register(UUID.randomUUID() + "@test.com", "STUDENT").get("accessToken").asText();
        call(post("/job-applications"), student, "{\"jobPostingId\":\"" + postingId + "\"}", 400);
    }

    private JsonNode register(String email, String role) throws Exception {
        String body = "{\"acceptTerms\":true,\"name\":\"u\",\"email\":\"%s\",\"password\":\"password123\",\"role\":\"%s\"}"
                .formatted(email, role);
        return call(post("/auth/register"), null, body, 201);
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
        String content = response.getContentAsString();
        return content.isEmpty() ? objectMapper.nullNode() : objectMapper.readTree(content);
    }
}
