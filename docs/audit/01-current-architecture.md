# 01 — Arquitetura atual

> **Revisão auditada:** `main` (`7f2f0fc`) + PR #4 (`devin/1796409250-fix-auth-roles-bugs`) + PR #5 (`devin/1796411681-close-crud-gaps`, `1b6d933`).
> Itens que só existem nos PRs abertos estão marcados com **[PR #4]** ou **[PR #5]**. Nenhum código foi alterado nesta auditoria.

## 1. Tecnologias e versões

| Camada | Tecnologia | Versão | Evidência |
|---|---|---|---|
| Linguagem | Java | 21 | `pom.xml` (`java.version`), `Dockerfile` (`eclipse-temurin:21`) |
| Framework | Spring Boot | 3.3.3 | `pom.xml` (`spring-boot-starter-parent`) |
| Web / Validação | spring-boot-starter-web, -validation | gerenciado pelo Boot | `pom.xml` |
| Persistência | Spring Data JPA / Hibernate | gerenciado pelo Boot | `pom.xml`, `application.yml` (`ddl-auto: validate`) |
| Banco | PostgreSQL | 16 (imagem `postgres:16-alpine`) | `docker-compose.yml` |
| Migrations | Flyway (`flyway-core`, `flyway-database-postgresql`) | gerenciado pelo Boot | `src/main/resources/db/migration` |
| Segurança | Spring Security + JJWT | `${jjwt.version}` | `pom.xml`, `infrastructure/security/*` |
| Cliente HTTP | Spring Cloud OpenFeign | 4.1.3 | `OpenAiClient` |
| Resiliência | Resilience4j (spring-boot3) | 2.2.0 | `Resilience4jConfig`, `@CircuitBreaker`/`@Retry` em `OpenAiEvaluationGateway` |
| Docs API | springdoc-openapi (webmvc-ui) | `${springdoc.version}` | `OpenApiConfig`, `/api-docs`, `/swagger-ui.html` |
| Observabilidade | Actuator, Micrometer Tracing (OTel bridge), OTLP exporter | gerenciado | `pom.xml`, `application.yml` (`management.*`) |
| Mapeamento | MapStruct | `${mapstruct.version}` | Declarado no `pom.xml`, **não utilizado** (nenhum `@Mapper` no código) |
| Boilerplate | Lombok | `${lombok.version}` | entidades e serviços |
| Testes | JUnit 5, Spring Boot Test, Spring Security Test, H2, Testcontainers (`junit-jupiter`, `postgresql`) | — | `pom.xml`; Testcontainers declarado mas **não usado** em nenhum teste |
| Build | Maven | 3.x (não há Maven Wrapper) | ausência de `mvnw` |

## 2. Estrutura de diretórios

```
src/main/java/com/careerflow/
├── domain/
│   ├── entities/        User, StudentProfile, Company, Challenge, Submission, StarEvaluation,
│   │                    JobApplication, Interview, Resume, JobPosting[PR #5] + enums
│   │   └── base/        BaseEntity (id UUID, auditoria, status ACTIVE/INACTIVE)
│   ├── events/          SubmissionCreatedEvent, EvaluationCompletedEvent
│   ├── repositories/    interfaces Spring Data JPA
│   └── valueobjects/    Role, Difficulty
├── application/
│   ├── dto/             records de request/response
│   ├── exceptions/      ResourceNotFoundException [PR #4]
│   ├── gateways/        AiEvaluationGateway (porta para IA)
│   ├── services/        regras de negócio + AccessPolicy [PR #4]
│   └── usecases/        UpdateStudentScoreUseCase
├── infrastructure/
│   ├── clients/         OpenAiClient (Feign), OpenAiEvaluationGateway
│   ├── config/          SecurityConfig, AsyncConfig, OpenApiConfig, Resilience4jConfig, AdminBootstrap [PR #4]
│   ├── observability/   RequestLoggingFilter
│   └── security/        JwtTokenProvider, JwtAuthenticationFilter, CustomUserDetailsService, UserPrincipal
└── interfaces/
    ├── handlers/        GlobalExceptionHandler
    └── rest/            13 controllers
src/main/resources/db/migration/   V1..V10 (+ V11 [PR #5])
docs/adr/                          ADR-001..005
docs/*.postman_collection.json     2 collections
http/                              arquivos .http (IntelliJ HTTP Client)
```

## 3. Padrões arquiteturais

- **Clean Architecture em camadas** (ADR-001): `domain` → `application` → `infrastructure`/`interfaces`.
  - Desvio: os repositórios em `domain/repositories` estendem `JpaRepository` (acoplamento do domínio ao Spring Data), e as entidades de domínio são entidades JPA (anotações `jakarta.persistence`). Na prática é uma arquitetura em camadas "pragmática", não hexagonal pura.
  - Serviços retornam DTOs diretamente; o mapeamento é manual (`toResponse`/`from`), MapStruct não é usado.
- **Gateway/Port** para IA: `AiEvaluationGateway` (application) implementado por `OpenAiEvaluationGateway` (infrastructure).
- **Eventos de domínio** (ADR-004): `SubmissionCreatedEvent` → `StarEvaluationService.handleSubmissionCreated` → `EvaluationCompletedEvent` → `UpdateStudentScoreUseCase.handle`. Assíncronos (`@Async`) e, no PR #4, `@TransactionalEventListener(AFTER_COMMIT)`. Eventos são **in-memory** (sem outbox/fila): se a aplicação cair entre o commit e o processamento, a avaliação é perdida.
- **DTOs como `record`** com Bean Validation.
- **Soft delete parcial**: `User.active`, `Challenge.active`, `JobPosting.active` [PR #5]; demais recursos usam delete físico. O campo `BaseEntity.status` existe em todas as tabelas, mas não é usado pela aplicação.

## 4. Dependências externas

| Dependência | Uso | Obrigatória? |
|---|---|---|
| PostgreSQL | persistência | Sim |
| OpenAI Chat Completions (`https://api.openai.com/v1/chat/completions`, modelo `gpt-4o-mini`) | avaliação STAR | Não — sem chave, cai no fallback (nota 5.0) |
| Coletor OTLP | exportação de traces | Não configurado (sem endpoint em `application.yml`) — NOT_VERIFIED se gera erros em runtime |

## 5. Banco de dados e migrations

| Migration | Tabelas |
|---|---|
| V1 | `users` |
| V2 | `student_profiles`, `student_skills` |
| V3 | `companies` (sem `UNIQUE(user_id)` no banco; entidade declara `unique = true`) |
| V4 | `job_applications` (índice em `status` da BaseEntity, não em `application_status`) |
| V5 | `interviews` |
| V6 | `resumes` |
| V7 | `challenges`, `challenge_skills` |
| V8 | `submissions` |
| V9 | `star_evaluations` (`UNIQUE(submission_id)`) |
| V10 | seed — **todo comentado**, não cria dados |
| V11 [PR #5] | `job_postings`, `job_posting_skills`, `job_applications.job_posting_id` |

Observações:
- Chaves UUID com `gen_random_uuid()`; colunas de auditoria (`create_by`, `created_date`, `last_modified_*`) e `status` em todas as tabelas.
- `ddl-auto: validate` em produção; nos testes o H2 usa `create-drop` com Flyway desligado (`application-test.yml`), então **as migrations não são exercitadas pelos testes**.
- Não há FKs com `ON DELETE` (exceto `job_posting_skills`), o que faz exclusões de empresa/usuário falharem por integridade (→ 409 no PR #4).

## 6. Serviços de infraestrutura

- `docker-compose.yml`: apenas `postgres` ativo (porta externa 5454). O serviço `api` está **comentado**.
- `Dockerfile` multi-stage (Maven no Alpine → JRE 21). Usa `-DskipTests`, que compila os testes; no `main` atual o build falha porque `AuthServiceTest` não compila (corrigido no PR #4).
- Não há Redis, fila, storage de arquivos, servidor de e-mail ou scheduler.
- Não há CI/CD (`.github/` inexistente).

## 7. Integração com inteligência artificial

- `OpenAiEvaluationGateway.evaluate`: monta prompt com desafio + respostas STAR, pede JSON com 4 notas (0–10) e feedback em português; `temperature 0.3`.
- Resiliência: `@Retry(name="openai")` (3 tentativas, 2s) + `@CircuitBreaker(name="openai")` (50% falha, janela 10). Configurado em `Resilience4jConfig`.
- Fallback (`fallbackScore`): grava nota 5.0 em todos os critérios com a mensagem "A avaliação será reprocessada em breve" — **não existe reprocessamento automático**; apenas `POST /evaluations/submission/{id}/evaluate` (ADMIN).
- O parse da resposta (`parseResponse`) não valida faixa 0–10 nem ausência de campos (NPE vira fallback).
- Sem controle de custo, limite de tokens, timeout explícito no Feign (o `timeout-ms` do YAML não é lido por nenhum código — NOT_VERIFIED se o Feign o aplica) nem log de uso.
- Nenhuma outra IA (transcrição, matching semântico, análise de currículo).

## 8. Configurações de ambientes

- Um único `application.yml` (sem profiles `dev`/`prod`) + `application-test.yml`.
- Variáveis: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `OPENAI_API_KEY`, `ADMIN_EMAIL`/`ADMIN_PASSWORD`/`ADMIN_NAME` [PR #4].
- Defaults inseguros embutidos: senha do banco e **segredo JWT padrão** no YAML; `logging.level.com.careerflow: DEBUG`; `tracing.sampling.probability: 1.0`.
- API em `:8787` com context-path `/api/v1`.

## 9. Autenticação e autorização

- **Autenticação**: `POST /auth/login` → `AuthenticationManager` (BCrypt) → JWT HS (chave Base64) com `sub`=userId, `email`, `role`, validade 24h. Também gera um "refresh token" de 7 dias **idêntico em formato ao access token** (sem claim de tipo) e **não existe endpoint de refresh** — o refresh token funciona como access token de longa duração.
- **Filtro**: `JwtAuthenticationFilter` valida assinatura, carrega o usuário pelo e-mail e (PR #4) ignora usuários inativos; o papel vem do banco a cada request.
- **Autorização**:
  - URL: `/auth/**`, `/actuator/**`, Swagger e `GET /challenges/**` públicos (+ `GET /job-postings/**` [PR #5]); demais autenticados (`SecurityConfig`).
  - Método: `@PreAuthorize("hasRole(...)")` nos controllers.
  - Objeto (propriedade): `AccessPolicy` [PR #4] usado em candidaturas, entrevistas, currículos, empresas, desafios, vagas e submissões (edição/exclusão). **Leituras de submissões, avaliações e perfis de estudante não verificam propriedade** (ver 03).
- **Papéis**: `ADMIN`, `STUDENT`, `COMPANY`, `INSTITUTION`. Cadastro público só `STUDENT`/`COMPANY`; ADMIN raiz via env e promoção por `PATCH /users/{id}/role` [PR #4].
- Sem CORS configurado, sem rate limiting, sem bloqueio por tentativas, sem verificação de e-mail, sem recuperação de senha.
