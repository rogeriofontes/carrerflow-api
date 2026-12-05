package com.careerflow.interfaces;

import com.careerflow.application.gateways.EmailGateway;
import com.careerflow.domain.entities.ApplicationStatus;
import com.careerflow.domain.entities.Company;
import com.careerflow.domain.entities.Institution;
import com.careerflow.domain.entities.JobApplication;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.CompanyRepository;
import com.careerflow.domain.repositories.InstitutionRepository;
import com.careerflow.domain.repositories.JobApplicationRepository;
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

import java.time.LocalDate;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AnalyticsExportIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private InstitutionRepository institutionRepository;
    @Autowired private JobApplicationRepository jobApplicationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    @MockBean private EmailGateway emailGateway;

    @Test
    void exportsMonthlyCountsByStatusScopedByRole() throws Exception {
        User companyUser = user(Role.COMPANY);
        Company company = companyRepository.save(Company.builder().user(companyUser).name("Export Co").segment("TI").build());
        User applicant = user(Role.STUDENT);
        for (int i = 0; i < 2; i++) {
            jobApplicationRepository.save(JobApplication.builder().user(applicant).company(company)
                    .position("Dev " + i).applicationStatus(ApplicationStatus.SCREENING)
                    .appliedAt(LocalDate.of(2020, 3, 10 + i)).build());
        }
        jobApplicationRepository.save(JobApplication.builder().user(applicant).company(company)
                .position("Old").applicationStatus(ApplicationStatus.SCREENING)
                .appliedAt(LocalDate.of(2019, 1, 1)).build());

        String admin = token(user(Role.ADMIN));
        mockMvc.perform(get("/analytics/export/applications.csv").param("from", "2020-01-01").param("to", "2020-12-31")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("applications.csv")))
                .andExpect(content().string(containsString("month,status,applications\n")))
                .andExpect(content().string(containsString("2020-03,SCREENING,2\n")))
                .andExpect(content().string(not(containsString("2019-01"))));

        mockMvc.perform(get("/analytics/export/applications.csv").accept(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"));

        mockMvc.perform(get("/analytics/export/applications.csv").param("from", "2021-01-01").param("to", "2020-01-01")
                        .accept("text/csv").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));

        User institutionUser = user(Role.INSTITUTION);
        institutionRepository.save(Institution.builder().user(institutionUser).name("Export Uni")
                .inviteCode(UUID.randomUUID().toString().substring(0, 8)).build());
        mockMvc.perform(get("/analytics/export/applications.csv").param("from", "2020-01-01").param("to", "2020-12-31")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(institutionUser)))
                .andExpect(status().isOk())
                .andExpect(content().string("month,status,applications\n"));

        mockMvc.perform(get("/analytics/export/applications.csv")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(user(Role.STUDENT))))
                .andExpect(status().isForbidden());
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
