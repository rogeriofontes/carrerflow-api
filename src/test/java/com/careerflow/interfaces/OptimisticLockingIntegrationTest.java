package com.careerflow.interfaces;

import com.careerflow.application.gateways.EmailGateway;
import com.careerflow.domain.entities.StudentProfile;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.repositories.StudentProfileRepository;
import com.careerflow.domain.repositories.UserRepository;
import com.careerflow.domain.valueobjects.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
class OptimisticLockingIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private StudentProfileRepository studentProfileRepository;

    @MockBean
    private EmailGateway emailGateway;

    @Test
    void staleUserWriteIsRejected() {
        User user = userRepository.save(User.builder().name("A").email(UUID.randomUUID() + "@test.com")
                .password("x").role(Role.STUDENT).build());
        User first = userRepository.findById(user.getId()).orElseThrow();
        User stale = userRepository.findById(user.getId()).orElseThrow();

        first.setName("B");
        userRepository.save(first);
        stale.setName("C");

        assertThrows(ObjectOptimisticLockingFailureException.class, () -> userRepository.save(stale));
        assertEquals("B", userRepository.findById(user.getId()).orElseThrow().getName());
    }

    @Test
    void staleStudentProfileWriteIsRejected() {
        User user = userRepository.save(User.builder().name("A").email(UUID.randomUUID() + "@test.com")
                .password("x").role(Role.STUDENT).build());
        StudentProfile profile = studentProfileRepository.save(StudentProfile.builder().user(user)
                .course("ADS").institution("X").build());
        StudentProfile first = studentProfileRepository.findById(profile.getId()).orElseThrow();
        StudentProfile stale = studentProfileRepository.findById(profile.getId()).orElseThrow();

        first.setCourse("SI");
        studentProfileRepository.save(first);
        stale.setCourse("CC");

        assertThrows(ObjectOptimisticLockingFailureException.class, () -> studentProfileRepository.save(stale));
    }
}
