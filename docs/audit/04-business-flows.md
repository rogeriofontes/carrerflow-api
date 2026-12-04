# 04 — Processos de negócio

> Revisão: `main` + PR #4 + PR #5. Legenda: ✅ implementado · ⚠️ incompleto · ❌ inexistente · 🔌 desconectado (existe, mas não se liga à etapa seguinte).

## Estudante

| # | Etapa | Status | Como está implementado / lacuna |
|---|---|---|---|
| 1 | Cadastro | ✅ | `POST /auth/register` (padrão `STUDENT`) [PR #4]. Sem verificação de e-mail. |
| 2 | Perfil | ✅ ⚠️ | `POST/PUT /students/me`. `institution` é texto livre (não vincula a uma instituição). |
| 3 | Currículo | 🔌 | `POST /resumes` guarda só título + URL. Não é usado por candidatura, matching nem empresa. |
| 4 | Desafio | ✅ | `GET /challenges` (público, filtros). |
| 5 | Submissão | ⚠️ | `POST /submissions`. Permite várias submissões no mesmo desafio e em desafio inativo. |
| 6 | Avaliação | ⚠️ | Assíncrona via IA; sem chave grava nota 5.0 como real; sem reprocessamento automático. Estudante consulta em `GET /evaluations/submission/{id}`. |
| 7 | Candidatura | ⚠️ | `POST /job-applications` com `jobPostingId` [PR #5] ou manual. O estudante informa status e data. 🔌 Não usa currículo nem nota STAR. |
| 8 | Entrevista | ⚠️ | `POST /interviews` aceita o próprio candidato; é só um registro de agendamento. |

**Desconexões principais:** currículo e nota STAR não chegam à empresa na candidatura; não há notificação entre etapas; o estudante não descobre vagas compatíveis (não há recomendação).

## Empresa

| # | Etapa | Status | Como está implementado / lacuna |
|---|---|---|---|
| 1 | Cadastro | ✅ | `POST /auth/register` com `role: COMPANY`. |
| 2 | Perfil | ✅ | `POST /companies`, `GET/PUT /companies/me`. Um usuário = uma empresa. |
| 3 | Vaga | ⚠️ | `/job-postings` só existe no PR #5. Não é possível listar candidatos por vaga diretamente (só `GET /job-applications` filtrando no cliente). |
| 4 | Matching | 🔌 | `POST /matching/search` busca estudantes por skills/nota, mas **não parte da vaga**, ignora `minChallengesCompleted` e não gera convite/contato. |
| 5 | Candidaturas | ⚠️ | Empresa vê as candidaturas para ela [PR #4] e pode alterar status, mas sem máquina de estados e sem ver currículo/perfil do candidato em um só lugar. |
| 6 | Entrevistas | ⚠️ | CRUD de agendamento; sem convite, confirmação, roteiro ou avaliação estruturada. |
| 7 | Resultado | ❌ | Não existe "contratação"/decisão final. `InterviewResult` e `ApplicationStatus.OFFER/REJECTED` são campos livres; nenhum evento ou indicador de contratação. |

## Instituição

| # | Etapa | Status | Como está implementado / lacuna |
|---|---|---|---|
| 1 | Cadastro | ⚠️ | Não é self-service: entra como STUDENT e um ADMIN promove para `INSTITUTION` (`PATCH /users/{id}/role`) [PR #4]. Não há perfil de instituição. |
| 2 | Vinculação de estudantes | ❌ | Inexistente. `StudentProfile.institution` é texto livre. |
| 3 | Acompanhamento | ❌ | Não há visão por aluno/turma; só `GET /submissions` (todas as submissões da plataforma) [PR #4]. |
| 4 | Indicadores de empregabilidade | ⚠️ | `GET /analytics/dashboard` é global (totais, média, por dificuldade, top 10). Não há indicadores de empregabilidade (candidaturas, entrevistas, contratações) nem filtro pela instituição. |

## Etapas inexistentes ou desconectadas (consolidado)

1. Entidade Instituição e vínculo estudante↔instituição.
2. Pipeline de candidatura por vaga (ATS mínimo) com transições controladas pela empresa.
3. Ligação candidatura ↔ currículo ↔ nota STAR.
4. Matching a partir de uma vaga, com convite ao estudante.
5. Decisão final/contratação e indicadores de empregabilidade.
6. Notificações em todas as transições.
7. Reprocessamento da avaliação de IA.
