package com.careerflow.interfaces;

import com.careerflow.application.gateways.EmailGateway;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationAndPasswordResetIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private EmailGateway emailGateway;

    @Test
    void applicationEventsNotifyTheOtherPartyInAppAndByEmail() throws Exception {
        String companyEmail = UUID.randomUUID() + "@test.com";
        String company = register(companyEmail, "COMPANY").get("accessToken").asText();
        String companyId = call(post("/companies"), company, "{\"name\":\"ACME\",\"segment\":\"Tech\"}", 201)
                .get("id").asText();
        String postingId = call(post("/job-postings"), company, """
                {"title":"Dev Jr","description":"d","workMode":"REMOTE","employmentType":"FULL_TIME",
                 "companyId":"%s","skills":["Java"]}
                """.formatted(companyId), 201).get("id").asText();
        String studentEmail = UUID.randomUUID() + "@test.com";
        String student = register(studentEmail, "STUDENT").get("accessToken").asText();
        String applicationId = call(post("/job-applications"), student,
                "{\"jobPostingId\":\"" + postingId + "\"}", 201).get("id").asText();

        assertEquals(1, call(get("/notifications/unread-count"), company, null, 200).get("unread").asInt());
        JsonNode received = call(get("/notifications"), company, null, 200).get("content").get(0);
        assertEquals("APPLICATION_RECEIVED", received.get("type").asText());
        verify(emailGateway, timeout(5000)).send(eq(companyEmail), anyString(), anyString());

        call(patch("/notifications/" + received.get("id").asText() + "/read"), student, null, 404);
        assertTrue(call(patch("/notifications/" + received.get("id").asText() + "/read"), company, null, 200)
                .get("read").asBoolean());
        assertEquals(0, call(get("/notifications/unread-count"), company, null, 200).get("unread").asInt());

        call(patch("/job-applications/" + applicationId + "/status"), company, "{\"status\":\"SCREENING\"}", 200);
        JsonNode changed = call(get("/notifications?unread=true"), student, null, 200);
        assertEquals(1, changed.get("totalElements").asInt());
        assertEquals("APPLICATION_STATUS_CHANGED", changed.get("content").get(0).get("type").asText());
        verify(emailGateway, timeout(5000)).send(eq(studentEmail), anyString(), anyString());

        assertEquals(1, call(patch("/notifications/read-all"), student, null, 200).get("updated").asInt());
        assertEquals(0, call(get("/notifications/unread-count"), student, null, 200).get("unread").asInt());
    }

    @Test
    void passwordResetIsSingleUseAndRevokesExistingSessions() throws Exception {
        String email = UUID.randomUUID() + "@test.com";
        String oldAccess = register(email, "STUDENT").get("accessToken").asText();

        call(post("/auth/forgot-password"), null, "{\"email\":\"nobody-" + email + "\"}", 202);
        verify(emailGateway, after(300).never()).send(eq("nobody-" + email), anyString(), anyString());

        call(post("/auth/forgot-password"), null, "{\"email\":\"" + email + "\"}", 202);
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailGateway, timeout(5000)).send(eq(email), anyString(), body.capture());
        Matcher matcher = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(body.getValue());
        assertTrue(matcher.find());
        String token = matcher.group(1);

        call(post("/auth/reset-password"), null, "{\"token\":\"wrong\",\"newPassword\":\"newpassword1\"}", 400);
        call(post("/auth/reset-password"), null,
                "{\"token\":\"" + token + "\",\"newPassword\":\"newpassword1\"}", 204);
        call(get("/users/me"), oldAccess, null, 401);
        call(post("/auth/login"), null, "{\"email\":\"" + email + "\",\"password\":\"password123\"}", 401);
        call(post("/auth/login"), null, "{\"email\":\"" + email + "\",\"password\":\"newpassword1\"}", 200);
        call(post("/auth/reset-password"), null,
                "{\"token\":\"" + token + "\",\"newPassword\":\"another123\"}", 400);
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
