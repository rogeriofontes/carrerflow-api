# 02 — Inventário funcional

> Revisão auditada: `main` + PR #4 + PR #5 (ver 01). Caminhos relativos a `src/main/java/com/careerflow/`. Endpoints relativos a `/api/v1`.
> **Frontend:** nenhum repositório de frontend do CareerFlow foi encontrado (ver 06); por isso "Integração com o frontend" é **NOT_VERIFIED** em todos os recursos.
> **Testes:** a suíte tem 13 testes (`AuthServiceTest` 4, `AuthControllerIntegrationTest` 4, `StarEvaluationTest` 4, `CareerFlowApplicationTests` 1). Exceto onde indicado, o recurso **não tem testes automatizados**. A validação E2E desta sessão foi manual (curl), não está versionada.

## Resumo

| Recurso | Classificação | Motivo principal |
|---|---|---|
| Usuários e autenticação | PARTIAL | Sem refresh real, recuperação de senha nem verificação de e-mail; refresh token aceito como access token |
| Estudantes | PARTIAL | CRUD completo [PR #5], mas perfis legíveis por qualquer usuário autenticado; instituição é texto livre |
| Empresas | PARTIAL | CRUD presente; exclusão física falha com dependências; `UNIQUE(user_id)` só na aplicação |
| Instituições de ensino | NOT_IMPLEMENTED | Só existe o papel `INSTITUTION` e o dashboard global |
| Desafios | COMPLETE | CRUD + filtros + propriedade da empresa [PR #4/#5] |
| Submissões | NEEDS_REFACTORING | Leituras sem controle de propriedade; submissões repetidas no mesmo desafio inflam `challengesCompleted` |
| Avaliações STAR | PARTIAL | Fallback grava nota 5.0 como se fosse real; sem reprocessamento nem revisão humana |
| Vagas de emprego | PARTIAL | Só existe no PR #5; sem pipeline de candidatos por vaga |
| Candidaturas | NEEDS_REFACTORING | Candidato pode mudar o próprio status (ex.: `OFFER`); sem máquina de estados; listas sem paginação |
| Entrevistas | NEEDS_REFACTORING | Registro de agendamento apenas; candidato pode criar/editar e definir `result` |
| Currículos | PARTIAL | Apenas título + URL; sem upload, versão ou vínculo com candidatura |
| Matching | PARTIAL | Filtro `minChallengesCompleted` é ignorado; sem matching por vaga |
| Analytics | PARTIAL | Indicadores globais, não segmentados por instituição/empresa |
| Notificações | NOT_IMPLEMENTED | Nenhum código |

---

## 1. Usuários e autenticação — PARTIAL

- **Entidades:** `domain/entities/User` (`name`, `email` único, `password` BCrypt, `role`, `active`).
- **Controllers:** `interfaces/rest/AuthController`, `UserController`.
- **Services:** `AuthService`, `UserService`; `infrastructure/config/AdminBootstrap` [PR #4]; segurança em `infrastructure/security/*`.
- **Repositories:** `UserRepository` (`findByEmail`, `existsByEmail`, `existsByRole`, `countByRoleAndActiveTrue` [PR #4]).
- **DTOs:** `RegisterRequest`, `AuthRequest`, `AuthResponse`, `UserResponse`, `UpdateRoleRequest` [PR #4], `UpdateUserRequest`, `ChangePasswordRequest` [PR #5].
- **Endpoints:**

| Método | Caminho | Permissão |
|---|---|---|
| POST | `/auth/register` | Público (só `STUDENT`/`COMPANY`; padrão `STUDENT`) [PR #4] |
| POST | `/auth/login` | Público |
| GET | `/users/me` | Autenticado |
| PUT | `/users/me` | Autenticado [PR #5] |
| PATCH | `/users/me/password` | Autenticado [PR #5] |
| GET | `/users`, `/users/{id}` | ADMIN |
| PATCH | `/users/{id}/role` | ADMIN [PR #4] |
| DELETE | `/users/{id}` (desativa) | ADMIN |

- **Regras de negócio:** e-mail único; ADMIN/INSTITUTION não podem ser auto-atribuídos; admin raiz criado por env se não houver admin ativo; não é possível rebaixar/desativar o último admin ativo; usuário inativo perde acesso imediatamente (filtro JWT) [PR #4]; troca de senha exige a senha atual [PR #5].
- **Validações:** `@Email`, `@NotBlank`, senha `@Size(min = 8)`.
- **Testes:** `AuthServiceTest` (registro, e-mail duplicado, recusa de ADMIN, padrão STUDENT) e `AuthControllerIntegrationTest` (registro, e-mail inválido, senha curta, login).
- **Pendências:** endpoint `/auth/refresh` (o `refreshToken` emitido em `JwtTokenProvider.generateRefreshToken` não tem claim de tipo e é aceito como access token — verificado: `GET /users/me` com refresh token → 200); logout/revogação; recuperação de senha; verificação de e-mail; bloqueio por tentativas; reativação de usuário; troca de e-mail.

## 2. Estudantes — PARTIAL

- **Entidades:** `StudentProfile` (1:1 com `User`, `course`, `institution` **texto livre**, `skills` (`student_skills`), `overallScore`, `challengesCompleted`).
- **Controller:** `StudentProfileController`. **Service:** `StudentProfileService`. **Repository:** `StudentProfileRepository` (`findByUserId`, `findByMinScore`, `findBySkillsIn`, `findBySkillsAndMinScore`).
- **DTOs:** `StudentProfileRequest`, `StudentProfileResponse` (inclui `name` do usuário).
- **Endpoints:** `POST /students`, `GET/PUT /students/me` (STUDENT/ADMIN); `DELETE /students/me` (STUDENT/ADMIN) e `DELETE /students/{id}` (ADMIN) [PR #5]; `GET /students`, `GET /students/{id}` (**qualquer autenticado**).
- **Regras:** um perfil por usuário; exclusão remove submissões e avaliações [PR #5]; score recalculado por evento.
- **Validações:** `course`, `institution` obrigatórios; ao menos uma skill.
- **Pendências:** vínculo com uma entidade Instituição; restringir leitura de perfis (hoje qualquer estudante lista todos os outros); campos de perfil profissional (LinkedIn, GitHub, cidade, disponibilidade, formação, período); foto; consentimento LGPD.

## 3. Empresas — PARTIAL

- **Entidade:** `Company` (`user` 1:1 na entidade, mas V3 **não tem `UNIQUE(user_id)`**; `name`, `segment`, `description`, `website`).
- **Controller:** `CompanyController`. **Service:** `CompanyService`. **Repository:** `CompanyRepository`.
- **DTOs:** `CompanyRequest`, `CompanyResponse`.
- **Endpoints:** `POST /companies`, `PUT /companies/{id}`, `GET/PUT /companies/me` (COMPANY/ADMIN); `GET /companies`, `GET /companies/{id}` (autenticado); `DELETE /companies/{id}` (ADMIN).
- **Regras:** `PUT /{id}` exige dono ou admin [PR #4]; um perfil por usuário (validação em `CompanyService.create`, PR #4).
- **Pendências:** `deleteById` é exclusão física e falha (409) se houver desafios/vagas/candidaturas; CNPJ, logo, endereço, recrutadores múltiplos por empresa (hoje 1 usuário = 1 empresa); constraint única no banco.

## 4. Instituições de ensino — NOT_IMPLEMENTED

- Existe apenas `Role.INSTITUTION` e o acesso a `GET /analytics/dashboard`.
- Não há entidade, tabela, controller ou service de instituição. `StudentProfile.institution` é um `String` livre, sem vínculo nem validação.
- Pendências: entidade `Institution`, vínculo/convite de estudantes, cursos/turmas, coordenadores, indicadores filtrados pela instituição.

## 5. Desafios — COMPLETE

- **Entidade:** `Challenge` (`title`, `description`, `difficulty` `EASY|MEDIUM|HARD|EXPERT`, `skills`, `company`, `active`).
- **Controller:** `ChallengeController`. **Service:** `ChallengeService`. **Repository:** `ChallengeRepository`.
- **DTOs:** `ChallengeRequest` (exige `companyId`), `ChallengeResponse`.
- **Endpoints:** `POST`, `PUT /{id}` [PR #5], `DELETE /{id}` (desativa) — COMPANY/ADMIN e dono da empresa [PR #4]; `GET /challenges`, `/{id}`, `/difficulty/{d}`, `/skills?skills=` — públicos.
- **Validações:** título, descrição, dificuldade, ≥1 skill, `companyId`.
- **Ressalvas (não impedem a classificação):** sem reativação; ADMIN precisa informar `companyId`; sem prazo, critérios de avaliação ou rubrica por desafio; `GET /challenges/{id}` devolve desafios inativos.

## 6. Submissões — NEEDS_REFACTORING

- **Entidade:** `Submission` (`student`, `challenge`, `situation`, `task`, `action`, `result`, `githubUrl`, `submittedAt`, `evaluation` 1:1).
- **Controller:** `SubmissionController`. **Service:** `SubmissionService`. **Repository:** `SubmissionRepository`.
- **DTOs:** `SubmissionRequest`, `SubmissionResponse` (inclui avaliação).
- **Endpoints:** `POST /submissions` (STUDENT/ADMIN); `PUT`/`DELETE /submissions/{id}` (dono/ADMIN) [PR #5]; `GET /submissions` (ADMIN/INSTITUTION) [PR #4]; `GET /submissions/{id}`, `/student/{studentId}`, `/challenge/{challengeId}` (**qualquer autenticado**).
- **Regras:** criação publica `SubmissionCreatedEvent` → avaliação assíncrona; edição reavalia [PR #5].
- **Problemas (evidência):**
  - Leitura sem verificação de propriedade: um estudante lê as submissões de outro (`GET /submissions/student/{id}` → 200, verificado).
  - `existsByStudentIdAndChallengeId` existe no repositório mas **não é usado**: duas submissões no mesmo desafio foram aceitas e `challengesCompleted` ficou 2 (verificado), porque `UpdateStudentScoreUseCase` usa `countByStudentId`.
  - Desafio inativo ainda aceita submissões (`SubmissionService.create` não verifica `active`).
  - Concorrência entre edição e avaliação (findings do Devin Review no PR #5).
  - `githubUrl` obrigatório (nem todo desafio STAR é código) e sem validação de URL.

## 7. Avaliações STAR — PARTIAL

- **Entidade:** `StarEvaluation` (4 notas, `finalScore`, `feedback`, `evaluatedAt`; `UNIQUE(submission_id)`). Pesos em `StarEvaluation.calculateFinalScore` (0.2/0.2/0.3/0.3).
- **Controller:** `EvaluationController`. **Service:** `StarEvaluationService`. **Gateway:** `AiEvaluationGateway` → `OpenAiEvaluationGateway`. **Use case:** `UpdateStudentScoreUseCase`.
- **Endpoints:** `GET /evaluations/submission/{id}` (**qualquer autenticado**); `POST /evaluations/submission/{id}/evaluate` (ADMIN; faz upsert desde o PR #4).
- **Testes:** `StarEvaluationTest` (cálculo da nota final).
- **Pendências:** distinguir avaliação "fallback" de avaliação real (hoje ambas gravam nota 5.0 e entram na média); fila de reprocessamento; validação das notas retornadas (0–10); avaliação/ajuste humano; histórico de avaliações; rubricas por desafio; controle de custo da IA.

## 8. Vagas de emprego — PARTIAL (somente no PR #5)

- **Entidade:** `JobPosting` (`company`, `title`, `description`, `location`, `workMode`, `employmentType`, `salaryMin/Max`, `skills`, `active`) — migration V11.
- **Controller:** `JobPostingController`. **Service:** `JobPostingService`. **Repository:** `JobPostingRepository`.
- **DTOs:** `JobPostingRequest`, `JobPostingResponse`.
- **Endpoints:** `POST`, `PUT /{id}`, `DELETE /{id}` (desativa) — COMPANY/ADMIN, dono da empresa; `GET /job-postings` (filtros `companyId`, `skills`) e `/{id}` — públicos.
- **Validações:** campos obrigatórios; `salaryMin ≤ salaryMax`.
- **Pendências:** listar candidaturas de uma vaga; prazo/encerramento; quantidade de vagas; requisitos/benefícios; desafios vinculados à vaga; matching vaga × estudante; o `main` ainda não tem esse recurso.

## 9. Candidaturas — NEEDS_REFACTORING

- **Entidade:** `JobApplication` (`user`, `company`, `jobPosting` [PR #5], `position`, `applicationStatus` `APPLIED|SCREENING|INTERVIEWING|OFFER|REJECTED|WITHDRAWN`, `appliedAt`, `notes`).
- **Controller:** `JobApplicationController`. **Service:** `JobApplicationService`. **Repository:** `JobApplicationRepository`.
- **DTOs:** `JobApplicationRequest`, `JobApplicationResponse`.
- **Endpoints:** `POST`, `GET` (filtros `userId`, `status`), `GET/PUT/DELETE /{id}` — autenticado + propriedade (candidato, empresa da candidatura ou ADMIN) [PR #4].
- **Problemas:**
  - O mesmo `PUT` é usado por candidato e empresa: o **candidato pode definir o próprio status** (`OFFER`) e a empresa pode reescrever `appliedAt`/`notes` do candidato. Não há máquina de estados nem histórico de transições.
  - `appliedAt` e `status` são informados pelo cliente na criação.
  - Listas retornam `List` (sem paginação).
  - Duplicidade/vaga inativa só verificadas na criação (findings PR #5).
  - Origem do modelo: parece um "tracker pessoal" de candidaturas, não um ATS.

## 10. Entrevistas — NEEDS_REFACTORING

- Detalhado em `05-interview-assessment.md`.
- **Entidade:** `Interview` (`jobApplication`, `scheduledAt`, `type`, `location`, `result` `PENDING|PASSED|FAILED|CANCELLED`, `notes`).
- **Endpoints:** CRUD em `/interviews` (filtro `jobApplicationId`); acesso pelo candidato, empresa da candidatura ou ADMIN [PR #4].
- **Problema:** o candidato pode criar entrevistas e definir `result=PASSED` (mesma regra de acesso de `JobApplicationService.findAccessible`).

## 11. Currículos — PARTIAL

- **Entidade:** `Resume` (`user`, `title`, `contentUrl`).
- **Controller/Service/Repository:** `ResumeController`, `ResumeService`, `ResumeRepository`. **DTOs:** `ResumeRequest`, `ResumeResponse`.
- **Endpoints:** CRUD em `/resumes` (dono/ADMIN) [PR #4].
- **Pendências:** upload de arquivo; validação da URL; currículo estruturado (experiências, formação); vínculo com candidatura; empresa não consegue ver o currículo do candidato.

## 12. Matching — PARTIAL

- **Service:** `MatchingService`; **Controller:** `MatchingController`; **DTO:** `MatchingRequest(skills, minScore, minChallengesCompleted)`.
- **Endpoint:** `POST /matching/search` (COMPANY/ADMIN), paginado.
- **Regras:** filtra por skills (qualquer uma) e `overallScore ≥ minScore`. Sem duplicatas (verificado).
- **Problemas:** `minChallengesCompleted` **é ignorado** (não aparece em `MatchingService`); nenhum ranking por aderência; não usa vagas; não respeita consentimento do estudante em ser encontrado.

## 13. Analytics — PARTIAL

- **Service:** `AnalyticsService`; **Controller:** `AnalyticsController`; **DTOs:** `DashboardResponse`, `TopStudentResponse`.
- **Endpoint:** `GET /analytics/dashboard` (ADMIN/INSTITUTION).
- **Indicadores:** totais de estudantes/empresas/desafios/submissões, média de nota (carrega **todas** as avaliações em memória via `findAll()`), submissões por dificuldade (real desde o PR #4), top 10 estudantes.
- **Pendências:** indicadores por instituição/curso/período; empregabilidade (candidaturas, entrevistas, contratações); para empresas; exportação.

## 14. Notificações — NOT_IMPLEMENTED

- Nenhuma entidade, serviço, dependência de e-mail/push ou evento consumidor de notificação. Os eventos existentes (`SubmissionCreatedEvent`, `EvaluationCompletedEvent`) poderiam alimentar notificações.
