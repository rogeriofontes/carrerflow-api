package com.careerflow.interfaces;

import com.careerflow.domain.entities.User;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "careerflow.storage.resume-dir=target/test-resumes")
class ResumeUploadIntegrationTest {

    private static final byte[] PDF = "%PDF-1.4 test".getBytes(StandardCharsets.US_ASCII);

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void uploadSignedDownloadAndDelete() throws Exception {
        String student = token(user(Role.STUDENT));
        mockMvc.perform(multipart("/resumes/upload").file(new MockMultipartFile("file", "cv.txt", "text/plain",
                        "hello".getBytes())).param("title", "CV").header(HttpHeaders.AUTHORIZATION, "Bearer " + student))
                .andExpect(status().isBadRequest());

        JsonNode created = json(mockMvc.perform(multipart("/resumes/upload")
                        .file(new MockMultipartFile("file", "../cv.pdf", "application/pdf", PDF))
                        .param("title", "CV").header(HttpHeaders.AUTHORIZATION, "Bearer " + student))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasFile").value(true))
                .andExpect(jsonPath("$.fileName").value("cv.pdf"))
                .andReturn().getResponse().getContentAsString());
        String id = created.get("id").asText();

        mockMvc.perform(get("/resumes/" + id + "/download-link")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(user(Role.STUDENT))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/resumes/" + id + "/download-link")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(user(Role.COMPANY))))
                .andExpect(status().isForbidden());

        String url = json(mockMvc.perform(get("/resumes/" + id + "/download-link")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("url").asText();
        String path = url.substring(url.indexOf("/resumes/"));
        mockMvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF)).andExpect(content().bytes(PDF));
        mockMvc.perform(get(path.replaceAll("signature=[0-9a-f]", "signature=0"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/resumes/" + id + "/file?expires=1&signature=" + "a".repeat(64)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/resumes/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + student))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(path)).andExpect(status().isNotFound());
        assertThat(java.nio.file.Files.list(java.nio.file.Path.of("target/test-resumes")).count()).isZero();
    }

    private JsonNode json(String body) throws Exception {
        return objectMapper.readTree(body);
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
