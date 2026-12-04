# 07 — Qualidade de software e dívida técnica

> Revisão: `main` + PR #4 + PR #5.

## 1. Testes

| Tipo | Situação | Evidência |
|---|---|---|
| Unitários | 8 testes: `AuthServiceTest` (4, Mockito), `StarEvaluationTest` (4, cálculo) | `src/test/java/...` |
| Integração | 4 testes em `AuthControllerIntegrationTest` (MockMvc + H2) + `contextLoads` | idem |
| Segurança | Nenhum teste de autorização/propriedade (403/BOLA) | — |
| Migrations | Não testadas: H2 com `create-drop` e Flyway desligado | `application-test.yml` |
| Testcontainers | Dependência declarada, não usada | `pom.xml` |
| E2E | Só manual (curl) nesta sessão; não versionado | — |
| Cobertura | NOT_VERIFIED — não há JaCoCo configurado. Estimativa qualitativa: só `AuthService` e `StarEvaluation.calculateFinalScore` têm teste; 13 de 14 services sem teste | `pom.xml` |

No `main` atual a suíte **não compila** (`AuthServiceTest` usa `User.builder().id()`); corrigido no PR #4 (13 testes passando).

## 2. Tratamento de exceções e respostas HTTP
- `GlobalExceptionHandler`: 400 (`IllegalArgumentException`, validação, JSON malformado), 401 (credenciais), 403 (`SecurityException`, `AccessDeniedException`), 404 (`ResourceNotFoundException`), 409 (`DataIntegrityViolationException`), 500 genérico [PR #4].
- Dívidas: uso de `IllegalArgumentException`/`SecurityException` genéricos em vez de exceções de domínio; dois formatos de corpo de erro (ver 06); sem `traceId` no corpo de erro; sem RFC 7807 (`ProblemDetail`).

## 3. Paginação
- Paginado (`Page`): usuários, estudantes, empresas, desafios, submissões, matching, vagas [PR #5].
- **Não paginado** (`List`): candidaturas, entrevistas, currículos.
- `Page` serializado direto (JSON instável no Spring Data 3.3; sem `@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)`).
- Sem limite máximo de `size` configurado (NOT_VERIFIED quanto ao default efetivo).

## 4. Logs
- `@Slf4j` em 14 classes, 24 chamadas de log. Padrão de console com `traceId`/`spanId`.
- `RequestLoggingFilter` loga método, URI, status e duração (sem usuário).
- `logging.level.com.careerflow: DEBUG` como padrão.
- Log do conteúdo bruto da IA em falha de parse.

## 5. Observabilidade
- Actuator: `health, info, metrics, prometheus` expostos e públicos; `prometheus` retorna **500** (sem `micrometer-registry-prometheus` no `pom.xml` — verificado).
- Tracing OTel com `sampling.probability: 1.0`; endpoint OTLP não configurado (NOT_VERIFIED se exporta).
- Sem métricas de negócio (avaliações por fallback, latência da IA, custo).

## 6. OpenAPI
- springdoc com esquema Bearer (`OpenApiConfig`), `@Tag`/`@Operation` nos controllers.
- Faltam exemplos, descrições de erros (`@ApiResponse`) e documentação dos enums.

## 7. Docker / Compose
- `Dockerfile` multi-stage ok (quebra no `main` por causa dos testes; ok com PR #4). Roda como root (sem `USER`), sem `HEALTHCHECK`.
- `docker-compose.yml`: só Postgres; serviço `api` comentado; `JWT_SECRET` de dev no comentário.
- Sem Maven Wrapper (`mvnw`): exige Maven instalado.

## 8. CI/CD
- **Inexistente**: não há `.github/workflows`, nem pipeline de build, teste, análise estática, scan de dependências ou deploy.

## 9. Dívidas técnicas (consolidado)

| ID | Dívida | Impacto | Evidência |
|---|---|---|---|
| TD-01 | Sem CI | Regressões chegam ao `main` (ex.: testes que não compilavam) | ausência de `.github/` |
| TD-02 | Auditoria JPA não habilitada | `create_by` fixo `root@localhost`, `last_modified_*` nulo | `BaseEntity`, sem `@EnableJpaAuditing` |
| TD-03 | `BaseEntity.status` não usado (coexiste com `active`) | confusão (já causou o bug do filtro por status) | `BaseEntity`, `JobApplicationRepository` |
| TD-04 | MapStruct e Testcontainers declarados sem uso | dependências mortas | `pom.xml` |
| TD-05 | Eventos in-memory sem outbox | avaliação perdida se a app cair após o commit | `StarEvaluationService.handleSubmissionCreated` |
| TD-06 | Fallback de IA grava nota como real | médias e ranking distorcidos | `OpenAiEvaluationGateway.fallbackScore` |
| TD-07 | `averageScore` calculado em memória | não escala | `AnalyticsService.getDashboard` (`findAll()`) |
| TD-08 | `challengesCompleted` = nº de submissões | métrica errada | `UpdateStudentScoreUseCase` (`countByStudentId`) |
| TD-09 | Índice em `job_applications.status` (BaseEntity) e não em `application_status` | consulta por status sem índice | V4 |
| TD-10 | `companies.user_id` sem `UNIQUE` no banco | duplicidade possível por corrida | V3 vs `Company` |
| TD-11 | Sem profiles de ambiente | defaults de dev em produção | `application.yml` único |
| TD-12 | Repositórios do domínio estendem `JpaRepository` | desvio da Clean Architecture (ADR-001) | `domain/repositories/*` |
| TD-13 | Seed V10 todo comentado | ambiente novo sem dados de demonstração | V10 |
| TD-14 | Documentação: SETUP/README longos e parcialmente desatualizados (porta, seed) — corrigido em parte no PR #4 | onboarding | `README.md`, `SETUP.md` |
| TD-15 | `timeout-ms`/`max-retries` do YAML não lidos pelo código | config sem efeito | `application.yml`, `Resilience4jConfig` |
| TD-16 | Concorrência (findings Devin Review PR #4/#5) | inconsistências raras | PR #4, PR #5 |
