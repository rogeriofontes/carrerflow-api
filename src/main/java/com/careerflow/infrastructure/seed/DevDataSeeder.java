package com.careerflow.infrastructure.seed;

import com.careerflow.domain.entities.*;
import com.careerflow.domain.repositories.*;
import com.careerflow.domain.valueobjects.Difficulty;
import com.careerflow.domain.valueobjects.Role;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Demo data for local development (profile {@code dev} only). Runs once: skipped when the demo student exists.
 * Every demo account uses {@link #PASSWORD}.
 */
@Component
@Profile("dev & !prod")
@ConditionalOnProperty(name = "careerflow.seed.enabled", havingValue = "true", matchIfMissing = true)
@Order(100)
@RequiredArgsConstructor
@Slf4j
public class DevDataSeeder implements ApplicationRunner {

    public static final String PASSWORD = "demo123!";
    public static final String STUDENT_EMAIL = "maria@student.com";
    private static final List<String> DEMO_EMAILS =
            List.of(STUDENT_EMAIL, "joao@student.com", "rh@techcorp.com", "coord@unixyz.edu.br");

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final JobPostingRepository jobPostingRepository;
    private final ChallengeRepository challengeRepository;
    private final InstitutionRepository institutionRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final SubmissionRepository submissionRepository;
    private final StarEvaluationRepository starEvaluationRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (DEMO_EMAILS.stream().anyMatch(email -> userRepository.findByEmail(email).isPresent())) {
            return;
        }
        String password = passwordEncoder.encode(PASSWORD);

        User companyUser = user("TechCorp RH", "rh@techcorp.com", Role.COMPANY, password);
        Company company = companyRepository.save(Company.builder().user(companyUser).name("TechCorp")
                .segment("Tecnologia").description("Empresa de software (dados de demonstração)")
                .website("https://techcorp.example").build());
        JobPosting javaJob = jobPostingRepository.save(JobPosting.builder().company(company)
                .title("Desenvolvedor Java Júnior").description("Desenvolvimento de APIs REST com Spring Boot.")
                .location("São Paulo, SP").workMode(WorkMode.HYBRID).employmentType(EmploymentType.FULL_TIME)
                .salaryMin(new BigDecimal("4000")).salaryMax(new BigDecimal("6000"))
                .skills(new java.util.ArrayList<>(List.of("Java", "Spring Boot", "PostgreSQL"))).build());
        jobPostingRepository.save(JobPosting.builder().company(company)
                .title("Estágio Frontend").description("Interfaces web com React.")
                .location("Remoto").workMode(WorkMode.REMOTE).employmentType(EmploymentType.INTERNSHIP)
                .salaryMin(new BigDecimal("1800")).salaryMax(new BigDecimal("2200"))
                .skills(new java.util.ArrayList<>(List.of("React", "TypeScript"))).build());
        Challenge apiChallenge = challengeRepository.save(Challenge.builder().company(company)
                .title("API REST com Spring Boot").description("Conte como você construiu uma API REST.")
                .difficulty(Difficulty.MEDIUM).skills(new java.util.ArrayList<>(List.of("Java", "Spring Boot"))).build());
        challengeRepository.save(Challenge.builder().company(company)
                .title("Modelagem de banco de dados").description("Conte como você modelou um banco relacional.")
                .difficulty(Difficulty.EASY).skills(new java.util.ArrayList<>(List.of("PostgreSQL"))).build());

        User institutionUser = user("Coordenação XYZ", "coord@unixyz.edu.br", Role.INSTITUTION, password);
        Institution institution = institutionRepository.save(Institution.builder().user(institutionUser)
                .name("Universidade XYZ").description("Instituição de demonstração")
                .website("https://unixyz.example").inviteCode("DEMOXYZ1").build());

        StudentProfile maria = student("Maria Silva", STUDENT_EMAIL, "Engenharia de Software", institution,
                List.of("Java", "Spring Boot", "PostgreSQL", "Docker"), password);
        StudentProfile joao = student("João Souza", "joao@student.com", "Análise e Desenvolvimento de Sistemas",
                institution, List.of("React", "TypeScript", "Java"), password);

        Submission submission = submissionRepository.save(Submission.builder().student(maria).challenge(apiChallenge)
                .situation("Projeto de TCC precisava expor dados de estágio.")
                .task("Criar uma API REST segura para o portal.")
                .action("Implementei a API com Spring Boot, JWT e PostgreSQL, com testes de integração.")
                .result("A API atendeu 300 alunos no semestre, sem incidentes.")
                .githubUrl("https://github.com/example/tcc-api").build());
        Double finalScore = StarEvaluation.calculateFinalScore(8.0, 7.5, 8.5, 8.0);
        starEvaluationRepository.save(StarEvaluation.builder().submission(submission)
                .situationScore(8.0).taskScore(7.5).actionScore(8.5).resultScore(8.0).finalScore(finalScore)
                .feedback("Boa descrição das ações; detalhe mais as métricas de resultado.")
                .evaluationStatus(EvaluationStatus.COMPLETED).attempts(1).evaluatedAt(LocalDateTime.now()).build());
        maria.setOverallScore(finalScore);
        maria.setChallengesCompleted(1);
        studentProfileRepository.save(maria);

        application(maria.getUser(), javaJob, ApplicationStatus.INTERVIEWING, 5);
        application(joao.getUser(), javaJob, ApplicationStatus.APPLIED, 1);

        log.info("Dev demo data created (password for all demo accounts: {})", PASSWORD);
    }

    private User user(String name, String email, Role role, String password) {
        return userRepository.save(User.builder().name(name).email(email).password(password).role(role).build());
    }

    private StudentProfile student(String name, String email, String course, Institution institution,
                                   List<String> skills, String password) {
        return studentProfileRepository.save(StudentProfile.builder()
                .user(user(name, email, Role.STUDENT, password)).course(course).institution(institution.getName())
                .linkedInstitution(institution).skills(new java.util.ArrayList<>(skills)).build());
    }

    private void application(User applicant, JobPosting posting, ApplicationStatus status, int daysAgo) {
        jobApplicationRepository.save(JobApplication.builder().user(applicant).company(posting.getCompany())
                .jobPosting(posting).position(posting.getTitle()).applicationStatus(status)
                .appliedAt(LocalDate.now().minusDays(daysAgo)).build());
    }
}
