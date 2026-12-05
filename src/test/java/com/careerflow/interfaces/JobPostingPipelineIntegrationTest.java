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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JobPostingPipelineIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void companySeesCandidatesAndMatchesOfItsPostingOnly() throws Exception {
        String skillA = "A-" + UUID.randomUUID();
        String skillB = "B-" + UUID.randomUUID();
        String company = token("COMPANY");
        String companyId = call(post("/companies"), company, "{\"name\":\"ACME\",\"segment\":\"Tech\"}", 201)
                .get("id").asText();
        String postingId = call(post("/job-postings"), company, """
                {"title":"Dev","description":"d","workMode":"REMOTE","employmentType":"FULL_TIME",
                 "companyId":"%s","skills":["%s","%s"]}
                """.formatted(companyId, skillA, skillB), 201).get("id").asText();

        String applicant = token("STUDENT");
        call(post("/students"), applicant, profile("\"" + skillA.toLowerCase() + "\""), 201);
        call(post("/resumes"), applicant, "{\"title\":\"CV\",\"contentUrl\":\"https://example.com/cv.pdf\"}", 201);
        call(post("/job-applications"), applicant, "{\"jobPostingId\":\"" + postingId + "\"}", 201);

        String fullMatch = token("STUDENT");
        String fullMatchProfile = call(post("/students"), fullMatch,
                profile("\"" + skillA + "\",\"" + skillB + "\""), 201).get("id").asText();
        call(post("/students"), token("STUDENT"), profile("\"Python\""), 201);

        JsonNode candidates = call(get("/job-postings/" + postingId + "/applications"), company, null, 200);
        assertEquals(1, candidates.get("totalElements").asInt());
        JsonNode candidate = candidates.get("content").get(0);
        assertEquals(50.0, candidate.get("skillMatch").asDouble());
        assertEquals(skillA, candidate.get("matchedSkills").get(0).asText());
        assertEquals(1, candidate.get("resumes").size());
        assertEquals("APPLIED", candidate.get("status").asText());
        assertEquals(0, call(get("/job-postings/" + postingId + "/applications?status=OFFER"), company, null, 200)
                .get("totalElements").asInt());

        JsonNode matches = call(get("/job-postings/" + postingId + "/matches"), company, null, 200);
        assertEquals(1, matches.get("totalElements").asInt());
        assertEquals(fullMatchProfile, matches.get("content").get(0).get("student").get("id").asText());
        assertEquals(100.0, matches.get("content").get(0).get("skillMatch").asDouble());

        String otherCompany = token("COMPANY");
        call(get("/job-postings/" + postingId + "/applications"), otherCompany, null, 403);
        call(get("/job-postings/" + postingId + "/matches"), otherCompany, null, 403);
        call(get("/job-postings/" + postingId + "/applications"), applicant, null, 403);
    }

    private static String profile(String skills) {
        return "{\"course\":\"ES\",\"institution\":\"UFU\",\"skills\":[" + skills + "]}";
    }

    private String token(String role) throws Exception {
        String body = "{\"acceptTerms\":true,\"name\":\"u\",\"email\":\"%s@test.com\",\"password\":\"password123\",\"role\":\"%s\"}"
                .formatted(UUID.randomUUID(), role);
        String response = mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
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
