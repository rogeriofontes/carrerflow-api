# CareerFlow API

Plataforma de empregabilidade acadêmica baseada em evidências reais de competências.

## Stack Tecnológica

| Tecnologia | Versão | Propósito |
|---|---|---|
| Java | 21 | Linguagem principal |
| Spring Boot | 3.3.3 | Framework backend |
| PostgreSQL | 16 | Banco de dados |
| Flyway | - | Migrations de banco |
| Spring Security + JWT | - | Autenticação e autorização |
| OpenFeign | 4.1.3 | Cliente HTTP declarativo |
| Resilience4j | 2.2.0 | Circuit Breaker, Retry |
| SpringDoc OpenAPI | 2.6.0 | Documentação Swagger |
| OpenTelemetry + Micrometer | - | Observabilidade |
| Docker + Docker Compose | - | Containerização |
| Lombok | - | Redução de boilerplate |

## Arquitetura

O projeto segue **Clean Architecture** com **DDD** e **Event-Driven Architecture**:

```
src/main/java/com/careerflow
├── domain/           # Entidades, Value Objects, Repositórios (interfaces), Domain Events
├── application/      # Use Cases, DTOs, Gateways (interfaces), Services
├── infrastructure/   # Config, Security, Persistence, Clients, Observability
└── interfaces/       # REST Controllers, Mappers, Exception Handlers
```

### Módulos

1. **Auth Module** - Autenticação JWT com RBAC
2. **User Module** - Gestão de usuários
3. **Student Profile Module** - Perfis de estudantes com skills
4. **Company Module** - Perfis de empresas
5. **Challenge Module** - Desafios práticos
6. **Submission Module** - Submissão de respostas STAR
7. **STAR Evaluation Module** - Avaliação automática com IA
8. **AI Feedback Module** - Integração com OpenAI
9. **Analytics Module** - Dashboard e métricas
10. **Matching Module** - Matching empresa-estudante

## Quick Start

### Pré-requisitos

- Docker e Docker Compose
- Java 21 (para desenvolvimento local)
- Maven 3.9+ (ou o wrapper `./mvnw`, que baixa o Maven 3.9.9)

### Executar com Docker Compose

```bash
# Subir Postgres + API (admin root padrão de dev: admin@careerflow.com / admin123!)
docker compose up -d --build

# A API estará disponível em: http://localhost:8787/api/v1
# Swagger UI: http://localhost:8787/api/v1/swagger-ui.html
```

### Executar localmente

```bash
# 1. Subir apenas o PostgreSQL
docker compose up -d postgres

# 2. Compilar e executar
./mvnw clean spring-boot:run
```

### Executar testes

```bash
mvn test
```

## Endpoints Principais

| Método | Endpoint | Descrição | Acesso |
|---|---|---|---|
| POST | `/auth/register` | Registrar usuário | Público |
| POST | `/auth/login` | Login | Público |
| POST | `/auth/refresh` | Trocar refresh token por novo par de tokens | Público |
| GET | `/users/me` | Perfil do usuário atual | Autenticado |
| PUT | `/users/me` | Editar o próprio nome | Autenticado |
| PATCH | `/users/me/password` | Trocar a própria senha | Autenticado |
| POST | `/students` | Criar perfil de estudante | STUDENT |
| DELETE | `/students/me` | Excluir o próprio perfil (e submissões) | STUDENT |
| POST | `/companies` | Criar perfil de empresa | COMPANY |
| GET | `/job-postings/{id}/applications` | Candidatos da vaga com perfil, nota STAR, aderência de skills e currículos (`?status=`) | COMPANY dona |
| GET | `/job-postings/{id}/matches` | Alunos aderentes às skills da vaga que ainda não se candidataram | COMPANY dona |
| POST | `/auth/forgot-password` | Envia link de redefinição de senha por e-mail (sempre 202) | Público |
| POST | `/auth/reset-password` | Define nova senha com o token; revoga todas as sessões | Público |
| GET | `/notifications` | Minhas notificações (`?unread=true`) | Autenticado |
| GET | `/notifications/unread-count` | Quantidade de não lidas | Autenticado |
| PATCH | `/notifications/{id}/read` | Marcar como lida | Autenticado |
| PATCH | `/notifications/read-all` | Marcar todas como lidas | Autenticado |
| POST | `/institutions` | Criar perfil da instituição (gera código de convite) | INSTITUTION |
| GET | `/institutions/me/students` | Alunos vinculados à instituição | INSTITUTION |
| POST | `/institutions/me/invite-code` | Gerar novo código de convite | INSTITUTION |
| POST | `/students/me/institution` | Vincular-se a uma instituição com `{"inviteCode"}` | STUDENT |
| DELETE | `/students/me/institution` | Desvincular-se da instituição | STUDENT |
| GET | `/challenges` | Listar desafios | Público |
| POST | `/challenges` | Criar desafio (`deadline` e `rubric` opcionais; submissões após o prazo recebem 400; a rubrica vai para a avaliação por IA) | COMPANY/ADMIN |
| PUT | `/challenges/{id}` | Editar desafio | Empresa dona/ADMIN |
| PATCH | `/challenges/{id}/activate` | Reativar desafio desativado | Empresa dona/ADMIN |
| GET | `/job-postings` | Listar vagas ativas (`companyId`, `skills`) | Público |
| POST/PUT/DELETE | `/job-postings[/{id}]` | Criar, editar e desativar vaga (`challengeIds`: desafios ativos da mesma empresa; omitido mantém, `[]` remove) | Empresa dona/ADMIN |
| POST | `/job-applications` | Candidatar-se (`jobPostingId`, ou `companyId` + `position`); nasce `APPLIED` | Autenticado |
| PATCH | `/job-applications/{id}/status` | Empresa: `SCREENING`/`INTERVIEWING`/`OFFER`/`REJECTED`; candidato: `WITHDRAWN` | Empresa da vaga/candidato/ADMIN |
| POST/PUT/DELETE | `/interviews[/{id}]` | Gerenciar entrevistas (candidato só consulta) | Empresa da candidatura/ADMIN |
| POST | `/submissions` | Submeter resposta STAR | STUDENT |
| PUT/DELETE | `/submissions/{id}` | Editar (reavalia) ou excluir submissão | Dono/ADMIN |
| GET | `/evaluations/submission/{id}` | Ver avaliação | Autenticado |
| GET | `/analytics/dashboard` | Dashboard | ADMIN/INSTITUTION |
| GET | `/analytics/export/applications.csv?from=&to=` | CSV de candidaturas por mês e status (padrão: últimos 12 meses) | ADMIN/INSTITUTION |
| POST | `/matching/search` | Buscar estudantes | COMPANY/ADMIN |

## Administrador (root)

O cadastro público (`POST /auth/register`) só aceita `STUDENT` ou `COMPANY`; sem `role`, o usuário vira `STUDENT`.
`ADMIN` e `INSTITUTION` são concedidos por um admin via `PATCH /users/{id}/role` com `{"role": "ADMIN"}`.

O primeiro admin é criado na subida da API, se ainda não existir nenhum, a partir de:

```bash
ADMIN_EMAIL=admin@careerflow.com ADMIN_PASSWORD='admin123!' mvn spring-boot:run
```

Se já existir um usuário com esse e-mail, ele é promovido a `ADMIN`. Não é possível rebaixar ou desativar o último admin ativo.

## Dados de demonstração (profile `dev`)

Com `SPRING_PROFILES_ACTIVE=dev` (padrão no `docker-compose`), a API cria na primeira subida um conjunto de dados de exemplo. Nunca roda em `prod`; desligue com `SEED_ENABLED=false`.

| Conta | Perfil | Senha |
|---|---|---|
| `maria@student.com` | STUDENT, com submissão avaliada (nota ~8.0) e candidatura em `INTERVIEWING` | `demo123!` |
| `joao@student.com` | STUDENT, candidatura em `APPLIED` | `demo123!` |
| `rh@techcorp.com` | COMPANY (TechCorp): 2 vagas e 2 desafios | `demo123!` |
| `coord@unixyz.edu.br` | INSTITUTION (Universidade XYZ, convite `DEMOXYZ1`), com os 2 alunos vinculados | `demo123!` |

A carga é ignorada se `maria@student.com` já existir.

## Score STAR

O score final é calculado com pesos diferentes para cada componente:

```
score = (situation × 0.2) + (task × 0.2) + (action × 0.3) + (result × 0.3)
```

## Variáveis de Ambiente

| Variável | Padrão | Descrição |
|---|---|---|
| `DB_HOST` | localhost | Host do PostgreSQL |
| `DB_PORT` | 5454 | Porta do PostgreSQL |
| `DB_NAME` | careerflow-db | Nome do banco |
| `DB_USER` | careerflow | Usuário do banco |
| `DB_PASSWORD` | careerflow@123 | Senha do banco |
| `SPRING_PROFILES_ACTIVE` | - (`dev` no compose) | `dev` carrega dados de demonstração; `prod` exige `DB_*` e `JWT_SECRET` (sem defaults), desliga Swagger e expõe só `health`/`info` |
| `CORS_ALLOWED_ORIGINS` | localhost:3000, localhost:5173 (vazio em `prod`) | Origens do frontend, separadas por vírgula |
| `SWAGGER_ENABLED` | false (só em `prod`) | Reativa o Swagger em `prod` |
| `AUTH_RATE_LIMIT` | 20 | Requisições por minuto, por IP, em `/auth/login`, `/auth/register` e `/auth/refresh` (acima → 429) |
| `EVALUATION_MAX_ATTEMPTS` | 5 | Tentativas de avaliação por IA antes de desistir (`FAILED`) |
| `ADMIN_EMAIL` | - | E-mail do admin root criado na subida |
| `ADMIN_PASSWORD` | - | Senha do admin root |
| `ADMIN_NAME` | Administrador | Nome do admin root |
| `JWT_SECRET` | (dev key) | Chave secreta JWT (Base64) |
| `OPENAI_API_KEY` | - | Chave da API OpenAI |

## ADRs (Architecture Decision Records)

- [ADR-001: Clean Architecture](docs/adr/001-clean-architecture.md)
- [ADR-002: JWT Authentication](docs/adr/002-jwt-authentication.md)
- [ADR-003: OpenAI Integration](docs/adr/003-openai-integration.md)
- [ADR-004: Event-Driven Architecture](docs/adr/004-event-driven-architecture.md)
- [ADR-005: Database Strategy](docs/adr/005-database-strategy.md)

## Postman Collection

Importe o arquivo `docs/CareerFlow.postman_collection.json` no Postman para testar todos os endpoints.

## Observabilidade

- **Structured Logging** com traceId e spanId
- **Spring Actuator** endpoints: `/actuator/health`, `/actuator/info`, `/actuator/metrics`, `/actuator/prometheus` (todos menos health/info exigem ADMIN). Em `prod` a exposição padrão é `health,info,prometheus` (`ACTUATOR_EXPOSURE`)
- **Métricas de negócio** (Prometheus, prefixo `careerflow_`):
  - `careerflow_ai_evaluation_seconds{outcome}`: latência e falhas da chamada à IA
  - `careerflow_star_evaluations_total{status}`: avaliações concluídas e falhas
  - `careerflow_star_evaluations_backlog{status}`: avaliações `PENDING`/`FAILED` aguardando reprocessamento
  - `careerflow_applications_created_total` e `careerflow_applications_status_changes_total{to}`
  - `careerflow_users_registered_total{role}`
- **Tracing:** amostragem em `TRACING_SAMPLING` (1.0 em dev, 0.1 em prod); exportação OTLP ligada com `MANAGEMENT_OTLP_TRACING_ENDPOINT` (ex.: `http://otel-collector:4318/v1/traces`)
- **OpenTelemetry** para tracing distribuído
- **Request Logging Filter** com tempo de resposta

## Resiliência

- **Circuit Breaker** para chamadas à OpenAI (Resilience4j)
- **Retry** automático com 3 tentativas
- **Fallback** com score padrão quando IA indisponível
- **Timeout** configurável para chamadas externas

## Notificações e e-mail

Eventos geram notificações no app e e-mail: nova candidatura (empresa), mudança de status (candidato ou empresa,
na desistência), entrevista agendada/atualizada (candidato) e avaliação STAR concluída (aluno).

| Variável | Padrão | Descrição |
|---|---|---|
| `MAIL_ENABLED` | `false` (`true` no compose) | Liga o envio por SMTP; desligado só registra no log |
| `MAIL_HOST` / `MAIL_PORT` | `localhost` / `1025` | Servidor SMTP |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | vazio | Credenciais SMTP |
| `MAIL_SMTP_AUTH` / `MAIL_STARTTLS` | `false` | Autenticação e STARTTLS (obrigatório quando `true`) |
| `MAIL_FROM` | `no-reply@careerflow.local` | Remetente |
| `FRONTEND_URL` | `http://localhost:5173` | Base do link de redefinição de senha |
| `PASSWORD_RESET_TTL_MINUTES` | `30` | Validade do token (uso único) |
| `PASSWORD_RESET_COOLDOWN_SECONDS` | `60` | Intervalo mínimo entre e-mails de recuperação para o mesmo usuário |

No `docker compose`, os e-mails caem no Mailpit: http://localhost:8025.

## Convenções da API

- **Listas paginadas:** todas as listagens aceitam `?page=0&size=20&sort=campo,desc` (máximo de 100 por página); campo inexistente devolve 400. Em candidaturas, ordene pela etapa com `sort=applicationStatus` (`status` é o estado do registro).
  e devolvem um objeto `Page` (`content`, `totalElements`, `totalPages`, `number`, `size`).
- **Erros:** toda resposta 4xx/5xx, inclusive 401, 403 e 429 vindos dos filtros de segurança, tem o mesmo formato:

```json
{"status":400,"error":"Bad Request","message":"Validation failed","path":"/api/v1/auth/register",
 "timestamp":"2026-12-04T18:00:00","fieldErrors":{"email":"Email is required"}}
```

`fieldErrors` só aparece em erros de validação.

## Testes e cobertura

`./mvnw verify` roda os testes (H2) e o `PostgresMigrationIntegrationTest`, que aplica todas as migrations num
PostgreSQL real via Testcontainers (é pulado se não houver Docker). O relatório JaCoCo fica em
`target/site/jacoco/index.html`; no CI ele é publicado como artefato `jacoco-report`, e o percentual de linhas
aparece no resumo do job. O build falha se a cobertura de linhas cair abaixo de 65% (`jacoco.minimum.line`).

## Privacidade (LGPD)

- **Consentimento:** `POST /auth/register` exige `"acceptTerms": true`. A versão aceita (`TERMS_VERSION`, padrão `1.0`)
  e a data ficam no usuário. `GET /users/me/consent` mostra a versão aceita e se está atualizada;
  `POST /users/me/consent` aceita a versão vigente (contas antigas ou após mudança dos termos).
- **Portabilidade:** `GET /users/me/export` devolve em JSON todos os dados do titular: conta, perfil, submissões com
  avaliações, empresa ou instituição, currículos, candidaturas, entrevistas e notificações.
- **Eliminação:** `DELETE /users/me` com `{"currentPassword": "..."}`, ou `DELETE /users/{id}/personal-data` pelo admin.
  - **Apagados:** perfil de estudante, submissões, avaliações, currículos, notificações e links de recuperação.
  - **Anonimizados:** nome e e-mail. A conta é desativada e todas as sessões caem.
  - **Mantidos:** as candidaturas continuam, sem notas, para preservar o histórico e os indicadores de empresas e
    instituições. Empresas e instituições (pessoas jurídicas) também ficam. O e-mail pode ser usado de novo num novo
    cadastro.
