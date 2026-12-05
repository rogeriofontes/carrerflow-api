package com.careerflow.interfaces;

import com.careerflow.application.dto.StarEvaluationResponse;
import com.careerflow.application.exceptions.AiEvaluationUnavailableException;
import com.careerflow.application.gateways.AiEvaluationGateway;
import com.careerflow.application.services.OutboxDispatcher;
import com.careerflow.domain.entities.OutboxStatus;
import com.careerflow.domain.repositories.OutboxEventRepository;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EvaluationLifecycleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OutboxDispatcher outboxDispatcher;

    @Autowired
    private OutboxEventRepository outboxRepository;

    @MockBean
    private AiEvaluationGateway aiEvaluationGateway;

    @Test
    void failedEvaluationHasNoScoreAndIsRetried() throws Exception {
        when(aiEvaluationGateway.evaluate(any(), any()))
                .thenThrow(new AiEvaluationUnavailableException("offline", null));

        String student = token("STUDENT");
        call(post("/students"), student, "{\"course\":\"ES\",\"institution\":\"UFU\",\"skills\":[\"Java\"]}");
        String company = token("COMPANY");
        String companyId = call(post("/companies"), company, "{\"name\":\"ACME\",\"segment\":\"Tech\"}").get("id").asText();
        String challengeId = call(post("/challenges"), company, """
                {"title":"API","description":"d","difficulty":"EASY","skills":["Java"],"companyId":"%s"}
                """.formatted(companyId)).get("id").asText();
        String submissionId = call(post("/submissions"), student, """
                {"challengeId":"%s","situation":"s","task":"t","action":"a","result":"r","githubUrl":"https://github.com/x"}
                """.formatted(challengeId)).get("id").asText();

        JsonNode failed = awaitStatus(student, submissionId, "FAILED");
        assertTrue(failed.get("finalScore").isNull());
        assertEquals(0.0, call(get("/students/me"), student, null).get("overallScore").asDouble());

        doReturn(new StarEvaluationResponse(null, null, 8.0, 8.0, 8.0, 8.0, 8.0, "ok", null))
                .when(aiEvaluationGateway).evaluate(any(), any());
        for (int i = 0; i < 50 && outboxRepository.findAll().stream()
                .noneMatch(e -> e.getAggregateId().toString().equals(submissionId) && e.getLastError() != null); i++) {
            Thread.sleep(100);
        }
        assertEquals(0, outboxDispatcher.processDue(java.time.LocalDateTime.now()));
        assertEquals(1, outboxDispatcher.processDue(java.time.LocalDateTime.now().plusHours(1)));

        JsonNode completed = awaitStatus(student, submissionId, "COMPLETED");
        assertEquals(8.0, completed.get("finalScore").asDouble());
        assertEquals(2, completed.get("attempts").asInt());
        var events = outboxRepository.findAll().stream()
                .filter(e -> e.getAggregateId().toString().equals(submissionId)).toList();
        assertEquals(1, events.size());
        assertEquals(OutboxStatus.DONE, events.get(0).getStatus());
    }

    private JsonNode awaitStatus(String token, String submissionId, String status) throws Exception {
        JsonNode evaluation = null;
        for (int i = 0; i < 50; i++) {
            evaluation = call(get("/evaluations/submission/" + submissionId), token, null);
            if (status.equals(evaluation.path("status").asText())) {
                return evaluation;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Evaluation did not reach " + status + ": " + evaluation);
    }

    private String token(String role) throws Exception {
        String body = "{\"acceptTerms\":true,\"name\":\"u\",\"email\":\"%s@test.com\",\"password\":\"password123\",\"role\":\"%s\"}"
                .formatted(UUID.randomUUID(), role);
        String response = mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    private JsonNode call(MockHttpServletRequestBuilder request, String token, String body) throws Exception {
        request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return objectMapper.readTree(mockMvc.perform(request).andReturn().getResponse().getContentAsString());
    }
}
