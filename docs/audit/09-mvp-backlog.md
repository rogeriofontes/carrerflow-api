# 09 — Backlog do MVP 1.0

> Complexidade: **S** (≤1 dia) · **M** (2–3 dias) · **L** (1 semana) · **XL** (>1 semana). Estimativas para 1 dev; servem para ordenação.
> Evidências: caminhos relativos a `src/main/java/com/careerflow/`. IDs de risco/dívida referem-se a 03 e 07.

## P0 — Bloqueadores do MVP

| ID | Módulo | Descrição | Complex. | Depende de | Critérios de aceite | Evidência |
|---|---|---|---|---|---|---|
| P0-01 | Plataforma | Revisar e fazer merge dos PRs #4 e #5 | S | — | `main` compila; 13+ testes verdes; cadastro como ADMIN → 400 | `main`: `AuthServiceTest` não compila; `RegisterRequest.role` livre |
| P0-02 | Auth | Refresh token com claim `type`, endpoint `POST /auth/refresh`, filtro recusa refresh como access | M | P0-01 | refresh em rota protegida → 401; `/auth/refresh` emite novo par; teste automatizado | `JwtTokenProvider.generateToken` (SEC-01) |
| P0-03 | Submissões/Avaliações | Controle de acesso nas leituras: dono, ADMIN, INSTITUTION vinculada e empresa dona do desafio | M | P0-01 | outro estudante → 403 em `GET /submissions/{id}`, `/student/{id}`, `/evaluations/submission/{id}`; testes | `SubmissionController`, `EvaluationController` (SEC-02) |
| P0-04 | Config | Profiles `dev`/`prod`; em `prod` falhar no start sem `JWT_SECRET`/`DB_PASSWORD`; logs INFO | S | — | app em `prod` sem `JWT_SECRET` não sobe | `application.yml` (SEC-03, TD-11) |
| P0-05 | Candidaturas/Entrevistas | Separar ações do candidato (criar, retirar) das da empresa (mudar status, criar/avaliar entrevista); máquina de estados de `ApplicationStatus` | M | P0-01 | candidato não consegue `OFFER` nem `result=PASSED` (403); transição inválida → 400; testes | `JobApplicationService.update`, `InterviewService` (SEC-04) |
| P0-06 | DevOps | CI (GitHub Actions): `mvn verify` em PR | S | P0-01 | PR com teste quebrado fica vermelho | ausência de `.github/` (TD-01) |
| P0-07 | API | CORS configurável por env (origens do frontend) | S | — | preflight da origem configurada → 200; outras → bloqueadas | `SecurityConfig` (SEC-10) |
| P0-08 | Segurança | Proteger Actuator (só `health` público) e Swagger em `prod` | S | P0-04 | `/actuator/metrics` sem token → 401 em `prod` | `SecurityConfig` (SEC-06, SEC-12) |

## P1 — Essenciais para o MVP

| ID | Módulo | Descrição | Complex. | Depende de | Critérios de aceite | Evidência |
|---|---|---|---|---|---|---|
| P1-01 | Instituições | Entidade `Institution` + perfil; vínculo estudante↔instituição (convite ou código) | L | P0-01 | instituição cadastra perfil; estudante vinculado; `StudentProfile.institution` passa a referenciar a entidade | `Role.INSTITUTION` sem entidade; `StudentProfile.institution` String |
| P1-02 | Analytics | Dashboard filtrado pela instituição do usuário + indicadores de empregabilidade (candidaturas, entrevistas, contratações) | M | P1-01, P1-05 | INSTITUTION vê só seus alunos; ADMIN vê global | `AnalyticsService.getDashboard` global |
| P1-03 | Avaliação STAR | Estado da avaliação (`PENDING/COMPLETED/FAILED`); fallback não grava nota; reprocessamento agendado; fallback fora das médias | M | P0-01 | sem chave OpenAI → `FAILED`, sem nota 5.0; job reprocessa; média ignora pendentes | `OpenAiEvaluationGateway.fallbackScore` (TD-06) |
| P1-04 | Submissões | Uma submissão por desafio (ou tentativas controladas); bloquear desafio inativo; `challengesCompleted` = desafios distintos | S | P0-01 | 2ª submissão → 400/409; contador correto | `existsByStudentIdAndChallengeId` não usado; `UpdateStudentScoreUseCase` (TD-08) |
| P1-05 | Vagas/Candidaturas | `GET /job-postings/{id}/applications` para a empresa; candidatura exibe perfil, currículo e nota STAR do candidato | M | P0-05 | empresa vê candidatos da vaga com currículo e nota; outro usuário → 403 | `JobApplicationResponse` só IDs |
| P1-06 | Candidaturas | Validar duplicidade e vaga ativa também no update; `UNIQUE(user_id, job_posting_id)` | S | P0-01 | update para vaga já candidatada → 400; constraint no banco | findings Devin Review PR #5 |
| P1-07 | Notificações | Módulo de notificações por e-mail (e in-app simples) para: avaliação concluída, mudança de status, entrevista agendada | L | P0-05, P1-03 | e-mail enviado em cada evento; preferências por usuário | inexistente |
| P1-08 | Auth | Recuperação de senha por e-mail; invalidar tokens após troca de senha | M | P1-07, P0-02 | fluxo "esqueci a senha" com token de uso único; tokens antigos → 401 | `UserService.changePassword` (SEC-08) |
| P1-09 | Privacidade | Restringir `GET /students` e `/students/{id}` (empresa via matching, instituição vinculada, ADMIN); opt-in de visibilidade | S | P1-01 | estudante não lista outros estudantes | `StudentProfileController` (SEC-05) |
| P1-10 | Matching | Aplicar `minChallengesCompleted`; matching a partir de uma vaga (`skills` da vaga) | S | P0-01 | filtro funciona; `POST /job-postings/{id}/matches` | `MatchingService` ignora o campo |
| P1-11 | Auditoria | `@EnableJpaAuditing` + `AuditorAware` com o usuário logado | S | — | `create_by`/`last_modified_by` com e-mail real | `BaseEntity` (SEC-09, TD-02) |
| P1-12 | Testes | Testes de autorização (403/404) e Testcontainers com Flyway para os fluxos principais | L | P0-02..P0-05 | CI roda testes com Postgres real; cobertura de services > 60% (JaCoCo) | 13 testes atuais (07) |
| P1-13 | API | Paginação em candidaturas, entrevistas e currículos; formato de página estável (`VIA_DTO`); erro único (`ProblemDetail`) | M | — | listas retornam página; um só formato de erro | `JobApplicationController` etc.; `GlobalExceptionHandler` |
| P1-14 | Seguranca | Rate limiting no login e no cadastro | S | — | >N tentativas/min → 429 | (SEC-07) |
| P1-15 | DevOps | Compose com serviço `api`, `HEALTHCHECK`, usuário não-root, Maven Wrapper | S | P0-04 | `docker compose up` sobe API + DB | `docker-compose.yml`, `Dockerfile` |
| P1-16 | LGPD | Termos/consentimento no cadastro; exclusão de conta (anonimização) e exportação de dados | M | P1-11 | usuário exclui a própria conta; dados pessoais anonimizados | (SEC-15) |
| P1-17 | Frontend | Auditar/conectar frontend (repositório não localizado) | NOT_VERIFIED | P0-02, P0-07 | acesso ao repositório; telas por perfil consumindo a API | 06 |

## P2 — Melhorias posteriores

| ID | Módulo | Descrição | Complex. | Depende de | Critérios de aceite | Evidência |
|---|---|---|---|---|---|---|
| P2-01 | Currículos | Upload de arquivo (PDF) com storage e URL assinada; currículo estruturado | M | P1-05 | upload ≤5 MB, tipo validado; download só por dono/empresa da candidatura | `Resume.contentUrl` |
| P2-02 | Empresas | Vários recrutadores por empresa; CNPJ; exclusão lógica | M | — | convite de recrutador; `DELETE` não quebra com dependências | `Company.user` 1:1; `CompanyService.deleteById` |
| P2-03 | Eventos | Outbox transacional para avaliações | M | P1-03 | reinício da app não perde avaliação | (TD-05) |
| P2-04 | Analytics | Agregações no banco; exportação CSV | S | P1-02 | média via SQL; CSV por período | `AnalyticsService` (TD-07) |
| P2-05 | Observabilidade | Prometheus registry, métricas de negócio (fallback IA, latência), OTLP configurado | S | P0-08 | `/actuator/prometheus` 200 autenticado | prometheus 500 |
| P2-06 | Desafios | Reativação, prazo, rubrica por desafio, desafios vinculados à vaga | M | — | empresa reativa; vaga referencia desafios | `ChallengeService` |
| P2-07 | Concorrência | Lock otimista (`@Version`) em `User`, `Submission`, `StudentProfile` | S | — | escrita concorrente → 409 | findings Devin Review PR #4/#5 |
| P2-08 | Limpeza | Remover MapStruct/Testcontainers não usados ou adotá-los; remover `BaseEntity.status` ou usá-lo; índice em `application_status`; `UNIQUE(companies.user_id)` | S | — | dependências mortas removidas; migrations novas | (TD-03, TD-04, TD-09, TD-10) |
| P2-09 | Seed | Seed de demonstração por profile `dev` (não em `prod`) | S | P0-04 | `dev` sobe com dados de exemplo | V10 comentado |

## P3 — Funcionalidades futuras

| ID | Módulo | Descrição | Complex. | Depende de | Critérios de aceite | Evidência |
|---|---|---|---|---|---|---|
| P3-01 | Interview Studio | Templates e banco de perguntas (texto/áudio/vídeo, tempo e tentativas) | L | P0-05 | empresa cria template com perguntas | inexistente (05) |
| P3-02 | Interview Studio | Convites com token temporário de uso único | M | P3-01, P1-07 | link expira; uso único | inexistente |
| P3-03 | Interview Studio | Gravação/envio de respostas com storage de mídia | XL | P3-02, P2-01 | resposta em vídeo salva e reproduzível pela empresa | inexistente |
| P3-04 | Interview Studio | Transcrição + avaliação por IA (reuso do gateway/Resilience4j) | L | P3-03 | resposta transcrita e pontuada | `AiEvaluationGateway` reutilizável |
| P3-05 | Interview Studio | Avaliação humana com rubrica, histórico e máquina de estados da sessão | L | P3-03 | avaliador registra nota; histórico consultável | inexistente |
| P3-06 | Matching | Matching semântico (embeddings) vaga × perfil × submissões | L | P1-10 | ranking por aderência | `MatchingService` por skills |
| P3-07 | Notificações | Push/WhatsApp e central de notificações | M | P1-07 | — | inexistente |
| P3-08 | Plataforma | Multi-tenant por instituição | XL | P1-01 | dados isolados por tenant | ADR-001 menciona multi-tenant futuro |
