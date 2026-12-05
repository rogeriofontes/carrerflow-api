package com.careerflow.interfaces;

import com.careerflow.domain.repositories.StudentProfileRepository;
import com.careerflow.domain.entities.StudentProfile;
import com.careerflow.application.dto.StarEvaluationResponse;
import com.careerflow.application.gateways.AiEvaluationGateway;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityFlowsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AiEvaluationGateway aiEvaluationGateway;

    @Autowired
    private StudentProfileRepository studentProfileRepository;

    @BeforeEach
    void stubAi() {
        when(aiEvaluationGateway.evaluate(any(), any())).thenReturn(
                new StarEvaluationResponse(null, null, 8.0, 8.0, 8.0, 8.0, 8.0, "ok", null));
    }

    @Test
    void refreshTokenIsNotAnAccessTokenAndCanBeExchanged() throws Exception {
        JsonNode auth = register("STUDENT");
        String refresh = auth.get("refreshToken").asText();
        String access = auth.get("accessToken").asText();

        mockMvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + refresh))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"refreshToken\":\"%s\"}", refresh)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        mockMvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"refreshToken\":\"%s\"}", access)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void passwordChangeRevokesPreviouslyIssuedTokens() throws Exception {
        JsonNode auth = register("STUDENT");
        String access = token(auth);
        String refresh = auth.get("refreshToken").asText();
        String email = auth.get("user").get("email").asText();

        call(patch("/users/me/password"), access, "{\"currentPassword\":\"password123\",\"newPassword\":\"newPassword123\"}")
                .andExpect(status().isNoContent());

        call(get("/users/me"), access, null).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"refreshToken\":\"%s\"}", refresh)))
                .andExpect(status().isUnauthorized());

        String login = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"email\":\"%s\",\"password\":\"newPassword123\"}", email)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        call(get("/users/me"), token(objectMapper.readTree(login)), null).andExpect(status().isOk());
    }

    @Test
    void submissionsAndEvaluationsAreOnlyReadableByAuthorizedUsers() throws Exception {
        Fixture f = fixture();
        String other = token(register("STUDENT"));
        profile(other);

        String submissionId = id(call(post("/submissions"), f.student, """
                {"challengeId":"%s","situation":"s","task":"t","action":"a","result":"r","githubUrl":"https://github.com/x"}
                """.formatted(f.challengeId)).andExpect(status().isCreated()));

        call(get("/submissions/" + submissionId), f.student, null).andExpect(status().isOk());
        call(get("/submissions/" + submissionId), f.company, null).andExpect(status().isOk());
        call(get("/submissions/" + submissionId), other, null).andExpect(status().isForbidden());
        call(get("/evaluations/submission/" + submissionId), other, null).andExpect(status().isForbidden());
        call(get("/submissions/student/" + f.studentProfileId), other, null).andExpect(status().isForbidden());
        call(get("/submissions/challenge/" + f.challengeId), other, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void onlyTheCompanyAdvancesAnApplicationAndTheApplicantCanWithdraw() throws Exception {
        Fixture f = fixture();
        String applicationId = id(call(post("/job-applications"), f.student, """
                {"companyId":"%s","position":"Dev","status":"OFFER"}
                """.formatted(f.companyId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APPLIED")));

        call(patch("/job-applications/" + applicationId + "/status"), f.student, "{\"status\":\"OFFER\"}")
                .andExpect(status().isForbidden());
        call(patch("/job-applications/" + applicationId + "/status"), f.company, "{\"status\":\"OFFER\"}")
                .andExpect(status().isBadRequest());
        call(patch("/job-applications/" + applicationId + "/status"), f.company, "{\"status\":\"SCREENING\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SCREENING"));
        call(patch("/job-applications/" + applicationId + "/status"), f.company, "{\"status\":\"WITHDRAWN\"}")
                .andExpect(status().isForbidden());
        call(patch("/job-applications/" + applicationId + "/status"), f.student, "{\"status\":\"WITHDRAWN\"}")
                .andExpect(status().isOk());
        call(patch("/job-applications/" + applicationId + "/status"), f.company, "{\"status\":\"INTERVIEWING\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyTheCompanyManagesInterviews() throws Exception {
        Fixture f = fixture();
        String applicationId = id(call(post("/job-applications"), f.student, """
                {"companyId":"%s","position":"Dev"}
                """.formatted(f.companyId)).andExpect(status().isCreated()));
        String body = """
                {"jobApplicationId":"%s","scheduledAt":"2030-01-10T14:00:00Z","type":"VIDEO","result":"PASSED"}
                """.formatted(applicationId);

        call(post("/interviews"), f.student, body).andExpect(status().isForbidden());
        String interviewId = id(call(post("/interviews"), f.company, body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.result").value("PENDING")));
        call(put("/interviews/" + interviewId), f.student, body).andExpect(status().isForbidden());
        call(get("/interviews/" + interviewId), f.student, null).andExpect(status().isOk());
        call(delete("/interviews/" + interviewId), f.student, null).andExpect(status().isForbidden());
    }

    @Test
    void secondSubmissionToTheSameChallengeIsRejected() throws Exception {
        Fixture f = fixture();
        String body = """
                {"challengeId":"%s","situation":"s","task":"t","action":"a","result":"r","githubUrl":"https://github.com/x"}
                """.formatted(f.challengeId);
        call(post("/submissions"), f.student, body).andExpect(status().isCreated());
        call(post("/submissions"), f.student, body).andExpect(status().isBadRequest());
    }

    @Test
    void studentProfilesAreHiddenFromOtherStudents() throws Exception {
        Fixture f = fixture();
        String other = token(register("STUDENT"));

        call(get("/students"), other, null).andExpect(status().isForbidden());
        call(get("/students/" + f.studentProfileId), other, null).andExpect(status().isForbidden());
        call(get("/students/" + f.studentProfileId), f.student, null).andExpect(status().isOk());
        call(get("/students/" + f.studentProfileId), f.company, null).andExpect(status().isOk());
        call(get("/students"), f.company, null).andExpect(status().isOk());
    }

    @Test
    void matchingAppliesMinimumCompletedChallenges() throws Exception {
        Fixture f = fixture();
        call(post("/matching/search"), f.company, "{\"skills\":[\"Java\"],\"minChallengesCompleted\":1000}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void auditColumnsRecordTheAuthenticatedUser() throws Exception {
        JsonNode auth = register("STUDENT");
        String profileId = profile(token(auth));
        StudentProfile saved = studentProfileRepository.findById(UUID.fromString(profileId)).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(auth.get("user").get("email").asText(), saved.getCreateBy());
    }

    @Test
    void corsAllowsOnlyConfiguredOrigins() throws Exception {
        mockMvc.perform(options("/challenges")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"));

        mockMvc.perform(options("/challenges")
                        .header(HttpHeaders.ORIGIN, "http://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void actuatorExposesOnlyHealthPublicly() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        String student = token(register("STUDENT"));
        call(get("/actuator/metrics"), student, null).andExpect(status().isForbidden());
    }

    private record Fixture(String student, String studentProfileId, String company, String companyId, String challengeId) {
    }

    private Fixture fixture() throws Exception {
        String student = token(register("STUDENT"));
        String studentProfileId = profile(student);
        String company = token(register("COMPANY"));
        String companyId = id(call(post("/companies"), company, "{\"name\":\"ACME\",\"segment\":\"Tech\"}")
                .andExpect(status().isCreated()));
        String challengeId = id(call(post("/challenges"), company, """
                {"title":"API","description":"d","difficulty":"EASY","skills":["Java"],"companyId":"%s"}
                """.formatted(companyId)).andExpect(status().isCreated()));
        return new Fixture(student, studentProfileId, company, companyId, challengeId);
    }

    private String profile(String token) throws Exception {
        return id(call(post("/students"), token, "{\"course\":\"ES\",\"institution\":\"UFU\",\"skills\":[\"Java\"]}")
                .andExpect(status().isCreated()));
    }

    private JsonNode register(String role) throws Exception {
        String body = json("{\"acceptTerms\":true,\"name\":\"u\",\"email\":\"%s@test.com\",\"password\":\"password123\",\"role\":\"%s\"}",
                UUID.randomUUID(), role);
        String response = mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response);
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String token, String body) throws Exception {
        request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private String id(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("id").asText();
    }

    private static String token(JsonNode auth) {
        return auth.get("accessToken").asText();
    }

    private static String json(String template, Object... args) {
        return template.formatted(args);
    }
}
