# 05 — Avaliação do módulo de entrevistas

> Revisão: `main` + PR #4 + PR #5. Objetivo: verificar o que existe e o que pode ser reaproveitado para o **CareerFlow Interview Studio**.

## O que existe

- **Entidade** `domain/entities/Interview`: `jobApplication` (obrigatório), `scheduledAt` (`Instant`), `type` (`PHONE|VIDEO|ONSITE|TECHNICAL|HR|BEHAVIORAL`), `location` (texto, 255), `result` (`PENDING|PASSED|FAILED|CANCELLED`), `notes` (2000).
- **Tabela** `interviews` (V5) com FK para `job_applications`.
- **Service** `InterviewService`: CRUD; acesso delegado a `JobApplicationService.findAccessible` (candidato, empresa da candidatura ou ADMIN) [PR #4]; listagem filtrada por papel.
- **Controller** `InterviewController`: `POST/GET /interviews`, `GET/PUT/DELETE /interviews/{id}`, filtro `jobApplicationId`.
- **DTOs** `InterviewRequest`, `InterviewResponse`.
- **Testes:** nenhum.

Em resumo: é um **registro de agendamento** de entrevista ligado a uma candidatura, sem conteúdo de entrevista.

## Checklist solicitado

| Componente | Existe? | Evidência |
|---|---|---|
| Templates de entrevistas | NÃO | nenhuma entidade/tabela |
| Banco de perguntas | NÃO | — |
| Perguntas em texto | NÃO | — (o mais próximo é `Challenge.description`) |
| Perguntas em áudio | NÃO | — |
| Perguntas em vídeo | NÃO | `InterviewType.VIDEO` é só um rótulo |
| Convites para candidatos | NÃO | sem entidade de convite nem envio |
| Tokens de acesso temporário | NÃO | só JWT de sessão (`JwtTokenProvider`) |
| Respostas dos candidatos | NÃO | (submissão STAR é o análogo mais próximo, ligada a desafio) |
| Controle de duração | NÃO | — |
| Controle de tentativas | NÃO | nem nas submissões (várias por desafio são aceitas) |
| Armazenamento de arquivos | NÃO | sem upload/storage; currículo é URL |
| Avaliação humana | NÃO | só `notes` livre e `result` |
| Avaliação por IA | NÃO (para entrevistas) | existe para STAR (`OpenAiEvaluationGateway`) |
| Transcrição | NÃO | — |
| Histórico | NÃO | sem tabela de eventos; auditoria não funciona (ver 03 SEC-09) |
| Máquina de estados | NÃO | `result` é alterado livremente por candidato e empresa via `PUT` |

## Problemas atuais
- O candidato pode criar entrevistas e marcar `result = PASSED` (mesma regra de acesso da empresa).
- `InterviewRequest.result` é obrigatório já na criação (deveria nascer `PENDING`).
- Sem validação de `scheduledAt` no futuro, sem fuso/duração, sem conflito de agenda.
- Atualização permite mover a entrevista para outra candidatura.

## Componentes reutilizáveis para o Interview Studio

| Componente existente | Reuso proposto |
|---|---|
| `AccessPolicy` + `JobApplicationService.findAccessible` | regra base de acesso (candidato × empresa × admin) |
| `AiEvaluationGateway` / `OpenAiEvaluationGateway` + Resilience4j (`@Retry`, `@CircuitBreaker`) | avaliação por IA de respostas de entrevista (texto/transcrição) |
| Modelo STAR (`StarEvaluation`, pesos em `calculateFinalScore`) | rubrica inicial para perguntas comportamentais |
| Eventos (`SubmissionCreatedEvent` → avaliação → `EvaluationCompletedEvent`) com `@TransactionalEventListener(AFTER_COMMIT)` [PR #4] | pipeline resposta enviada → transcrição → avaliação → nota |
| `Interview` + `JobApplication` + `JobPosting` [PR #5] | contexto da entrevista (vaga, empresa, candidato) |
| `JwtTokenProvider` (assinatura HS) | base para tokens de convite de uso único (precisa de claim de tipo e expiração curta) |
| `GlobalExceptionHandler` (400/403/404/409) [PR #4] | padrão de erros |
| `BaseEntity` | IDs UUID e campos de auditoria (após habilitar `@EnableJpaAuditing`) |

## O que precisará ser criado (não existe)
`InterviewTemplate`, `Question` (texto/áudio/vídeo, tempo limite, tentativas), `InterviewInvitation` (token temporário, expiração, status), `InterviewSession`/`Attempt`, `Answer` (mídia + texto), storage de arquivos (S3 ou similar) com URLs assinadas, transcrição, `HumanReview`/rubrica, máquina de estados (`INVITED → STARTED → SUBMITTED → TRANSCRIBED → EVALUATED → REVIEWED`), histórico de eventos e notificações.
