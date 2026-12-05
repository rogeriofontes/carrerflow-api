package com.careerflow.interfaces;

import com.careerflow.application.gateways.EmailGateway;
import com.careerflow.domain.repositories.UserRepository;
import com.careerflow.infrastructure.seed.DevDataSeeder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"test", "dev"})
class DevDataSeederIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DevDataSeeder seeder;

    @Autowired
    private UserRepository userRepository;

    @MockBean
    private EmailGateway emailGateway;

    @Test
    void devProfileSeedsLoginableDemoDataOnlyOnce() throws Exception {
        for (String email : new String[]{DevDataSeeder.STUDENT_EMAIL, "rh@techcorp.com", "coord@unixyz.edu.br"}) {
            mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"password\":\"" + DevDataSeeder.PASSWORD + "\"}"))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(get("/job-postings")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        long users = userRepository.count();
        seeder.run(new DefaultApplicationArguments());
        assertEquals(users, userRepository.count());
    }
}
