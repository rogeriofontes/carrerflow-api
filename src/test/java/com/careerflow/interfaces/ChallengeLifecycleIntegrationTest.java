package com.careerflow.interfaces;

import com.careerflow.application.gateways.EmailGateway;
import com.careerflow.domain.entities.Company;
import com.careerflow.domain.entities.StudentProfile;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.CompanyRepository;
import com.careerflow.domain.repositories.StudentProfileRepository;
import com.careerflow.domain.repositories.UserRepository;
import com.careerflow.domain.valueobjects.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ChallengeLifecycleIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private StudentProfileRepository studentProfileRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    @MockBean private EmailGateway emailGateway;

    @Test
    void deadlineRubricReactivationAndPostingLinks() throws Exception {
        User owner = user(Role.COMPANY);
        Company company = companyRepository.save(Company.builder().user(owner).name("Co").segment("TI").build());
        String companyToken = token(owner);
        User student = user(Role.STUDENT);
        studentProfileRepository.save(StudentProfile.builder().user(student).course("ADS").institution("X").skills(new ArrayList<>(List.of("Java"))).build());
        String studentToken = token(student);

        String expired = id(call(post("/challenges"), companyToken, challenge(company.getId(), "2020-01-01T00:00:00", "Use métricas"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rubric").value("Use métricas"))
                .andExpect(jsonPath("$.deadline").value("2020-01-01T00:00:00")));
        call(post("/submissions"), studentToken, submission(expired)).andExpect(status().isBadRequest());

        String open = id(call(post("/challenges"), companyToken, challenge(company.getId(), "2999-01-01T00:00:00", null))
                .andExpect(status().isCreated()));
        call(delete("/challenges/" + open), companyToken, null).andExpect(status().isNoContent());
        call(patch("/challenges/" + open + "/activate"), studentToken, null).andExpect(status().isForbidden());
        call(patch("/challenges/" + open + "/activate"), companyToken, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(true));
        call(post("/submissions"), studentToken, submission(open)).andExpect(status().isCreated());

        User otherOwner = user(Role.COMPANY);
        Company other = companyRepository.save(Company.builder().user(otherOwner).name("Other").segment("TI").build());
        String foreign = id(call(post("/challenges"), token(otherOwner), challenge(other.getId(), null, null)));

        call(post("/job-postings"), companyToken, posting(company.getId(), List.of(foreign)))
                .andExpect(status().isBadRequest());
        String postingId = id(call(post("/job-postings"), companyToken, posting(company.getId(), List.of(open, open)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.challengeIds.length()").value(1))
                .andExpect(jsonPath("$.challengeIds[0]").value(open)));
        call(put("/job-postings/" + postingId), companyToken, posting(company.getId(), null))
                .andExpect(status().isOk()).andExpect(jsonPath("$.challengeIds[0]").value(open));
        User admin = user(Role.ADMIN);
        call(put("/challenges/" + open), token(admin), challenge(other.getId(), null, null)).andExpect(status().isOk());
        mockMvc.perform(get("/job-postings/" + postingId))
                .andExpect(status().isOk()).andExpect(jsonPath("$.challengeIds.length()").value(0));
        call(put("/job-postings/" + postingId), companyToken, posting(company.getId(), List.of()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.challengeIds.length()").value(0));
        mockMvc.perform(get("/job-postings/" + postingId)).andExpect(status().isOk());
    }

    private String challenge(UUID companyId, String deadline, String rubric) throws Exception {
        java.util.Map<String, Object> body = new java.util.HashMap<>(java.util.Map.of("title", "Desafio",
                "description", "Descreva", "difficulty", "EASY", "skills", List.of("Java"), "companyId", companyId));
        body.put("deadline", deadline);
        body.put("rubric", rubric);
        return objectMapper.writeValueAsString(body);
    }

    private String posting(UUID companyId, List<String> challengeIds) throws Exception {
        java.util.Map<String, Object> body = new java.util.HashMap<>(java.util.Map.of("companyId", companyId,
                "title", "Dev", "description", "Vaga", "workMode", "REMOTE", "employmentType", "FULL_TIME"));
        body.put("challengeIds", challengeIds);
        return objectMapper.writeValueAsString(body);
    }

    private static String submission(String challengeId) {
        return "{\"challengeId\":\"" + challengeId + "\",\"situation\":\"s\",\"task\":\"t\",\"action\":\"a\","
                + "\"result\":\"r\",\"githubUrl\":\"https://github.com/x/y\"}";
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String token, String json) throws Exception {
        request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mockMvc.perform(request);
    }

    private String id(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("id").asText();
    }

    private User user(Role role) {
        return userRepository.save(User.builder().name(role.name()).email(UUID.randomUUID() + "@test.com")
                .password(passwordEncoder.encode("password123")).role(role).build());
    }

    private String token(User user) throws Exception {
        String body = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + user.getEmail() + "\",\"password\":\"password123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("accessToken").asText();
    }
}
