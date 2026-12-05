package com.careerflow.interfaces;

import com.careerflow.application.gateways.EmailGateway;
import com.careerflow.domain.entities.User;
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

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CompanyRecruitersIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    @MockBean private EmailGateway emailGateway;

    @Test
    void cnpjRecruitersAndSoftDelete() throws Exception {
        User owner = user(Role.COMPANY);
        String ownerToken = token(owner);
        call(post("/companies"), ownerToken, company("11.222.333/0001-82")).andExpect(status().isBadRequest());
        String companyId = id(call(post("/companies"), ownerToken, company("11.222.333/0001-81"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.cnpj").value("11222333000181")));
        call(post("/companies"), token(user(Role.COMPANY)), company("11222333000181")).andExpect(status().isBadRequest());

        User recruiter = user(Role.COMPANY);
        String recruiterToken = token(recruiter);
        call(post("/companies/" + companyId + "/recruiters"), ownerToken, email(user(Role.STUDENT)))
                .andExpect(status().isBadRequest());
        call(post("/companies/" + companyId + "/recruiters"), ownerToken, email(recruiter)).andExpect(status().isCreated());
        call(post("/companies/" + companyId + "/recruiters"), recruiterToken, email(user(Role.COMPANY)))
                .andExpect(status().isForbidden());
        call(get("/companies/" + companyId + "/recruiters"), recruiterToken, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        call(get("/companies/me"), recruiterToken, null).andExpect(jsonPath("$.id").value(companyId));
        call(put("/companies/me"), recruiterToken, company(null)).andExpect(status().isForbidden());
        call(post("/companies"), recruiterToken, company(null)).andExpect(status().isBadRequest());

        call(put("/companies/me"), ownerToken, company(null)).andExpect(jsonPath("$.cnpj").value("11222333000181"));
        String postingId = id(call(post("/job-postings"), recruiterToken, posting(companyId)).andExpect(status().isCreated()));

        call(delete("/companies/" + companyId + "/recruiters/" + recruiter.getId()), ownerToken, null)
                .andExpect(status().isNoContent());
        call(post("/job-postings"), recruiterToken, posting(companyId)).andExpect(status().isForbidden());

        call(delete("/companies/" + companyId), token(user(Role.ADMIN)), null).andExpect(status().isNoContent());
        mockMvc.perform(get("/job-postings/" + postingId)).andExpect(jsonPath("$.active").value(false));
        call(get("/companies/" + companyId), ownerToken, null).andExpect(jsonPath("$.active").value(false));
        call(post("/job-postings"), ownerToken, posting(companyId)).andExpect(status().isBadRequest());
    }

    private static String company(String cnpj) {
        return "{\"name\":\"Co\",\"segment\":\"TI\"" + (cnpj != null ? ",\"cnpj\":\"" + cnpj + "\"" : "") + "}";
    }

    private static String email(User user) {
        return "{\"email\":\"" + user.getEmail() + "\"}";
    }

    private static String posting(String companyId) {
        return "{\"companyId\":\"" + companyId + "\",\"title\":\"Dev\",\"description\":\"Vaga\","
                + "\"workMode\":\"REMOTE\",\"employmentType\":\"FULL_TIME\"}";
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
