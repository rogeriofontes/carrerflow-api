# 03 — Avaliação de segurança

> Revisão: `main` + PR #4 + PR #5. Severidade: **CRÍTICA / ALTA / MÉDIA / BAIXA**. "Verificado" = reproduzido contra a API local nesta auditoria.
> No `main` atual (sem os PRs) os riscos são maiores: qualquer pessoa se cadastra como ADMIN e candidaturas/entrevistas/currículos não têm controle de dono. Esses pontos estão corrigidos no PR #4 e **não** estão listados abaixo como abertos.

## Resumo de riscos abertos

| ID | Risco | Severidade | Evidência |
|---|---|---|---|
| SEC-01 | Refresh token aceito como access token (7 dias), sem endpoint de refresh nem revogação | ALTA | `JwtTokenProvider.generateToken` (sem claim de tipo); verificado `GET /users/me` com refresh → 200 |
| SEC-02 | BOLA em leitura de submissões e avaliações (respostas STAR e feedback de outros estudantes) | ALTA | `SubmissionController.findById/findByStudent/findByChallenge`, `EvaluationController.findBySubmission` sem `@PreAuthorize` nem checagem de dono; verificado → 200 |
| SEC-03 | Segredo JWT padrão embutido no `application.yml` | ALTA (se usado em produção) | `careerflow.jwt.secret: ${JWT_SECRET:Y2Fy...}` |
| SEC-04 | Candidato altera o próprio status de candidatura e o resultado da entrevista | ALTA (integridade de negócio) | `JobApplicationService.update`, `InterviewService.create/update` usam a mesma regra de acesso para candidato e empresa |
| SEC-05 | Perfis de estudante (nome, instituição, skills, nota) listáveis por qualquer usuário autenticado, inclusive outros estudantes | MÉDIA (LGPD) | `StudentProfileController.findAll/findById` sem `@PreAuthorize` |
| SEC-06 | Actuator público (`/actuator/**` permitAll) expondo `metrics` (verificado 200) | MÉDIA | `SecurityConfig`, `management.endpoints.web.exposure.include` |
| SEC-07 | Sem rate limiting / bloqueio de força bruta no login | MÉDIA | ausência de filtro/config |
| SEC-08 | Tokens continuam válidos após troca de senha | MÉDIA | `UserService.changePassword` [PR #5]; ADR-002 aceita o trade-off |
| SEC-09 | Sem trilha de auditoria: `create_by` sempre `root@localhost`, `last_modified_*` nulo | MÉDIA | `BaseEntity.CURRENT_USER`; não há `@EnableJpaAuditing` nem `AuditorAware` |
| SEC-10 | Sem CORS configurado (preflight → 401) | MÉDIA (bloqueia frontend; risco se aberto às pressas com `*`) | verificado `OPTIONS /challenges` → 401 |
| SEC-11 | Logs em DEBUG por padrão e log do conteúdo bruto da resposta da IA em erro de parse | BAIXA | `application.yml`, `OpenAiEvaluationGateway.parseResponse` |
| SEC-12 | Swagger/OpenAPI público em produção | BAIXA | `SecurityConfig` |
| SEC-13 | `contentUrl` de currículo e `githubUrl` sem validação de formato/esquema | BAIXA | `ResumeRequest`, `SubmissionRequest` |
| SEC-14 | Corridas: última remoção concorrente de admin; avaliação antiga sobrescrevendo a nova; contagem de score | BAIXA | findings Devin Review PR #4/#5 |
| SEC-15 | Exclusão/retensão de dados não atende LGPD (sem exportação, anonimização ou exclusão de conta) | MÉDIA | apenas `DELETE /users/{id}` (desativa) e `DELETE /students/me` [PR #5] |

## 1. Autenticação e autorização
- JWT HS com chave Base64; validade 24h; papel lido do banco a cada request [PR #4]; usuário inativo bloqueado [PR #4].
- Ver SEC-01, SEC-03, SEC-07, SEC-08. Não há MFA, verificação de e-mail nem recuperação de senha.

## 2. RBAC
- Papéis aplicados com `@PreAuthorize` por método. Cobertura por controller:

| Controller | Protegido por papel | Observação |
|---|---|---|
| Auth | público | ok |
| User | ADMIN (exceto `/me`) | ok |
| StudentProfile | escrita STUDENT/ADMIN; **leitura aberta** | SEC-05 |
| Company | escrita COMPANY/ADMIN; leitura aberta a autenticados | dados empresariais, baixo risco |
| Challenge | escrita COMPANY/ADMIN; leitura pública | ok |
| Submission | criação STUDENT/ADMIN; lista geral ADMIN/INSTITUTION [PR #4]; **demais leituras abertas** | SEC-02 |
| Evaluation | reavaliação ADMIN; **leitura aberta** | SEC-02 |
| JobApplication/Interview/Resume | sem papel; checagem de propriedade no service [PR #4] | SEC-04 |
| JobPosting [PR #5] | escrita COMPANY/ADMIN; leitura pública | ok |
| Matching | COMPANY/ADMIN | ok |
| Analytics | ADMIN/INSTITUTION | dados globais para qualquer instituição |

## 3. Controle de propriedade
- `application/services/AccessPolicy` [PR #4] centraliza "admin ou dono". Usado em candidaturas, entrevistas, currículos, empresas, desafios, vagas, submissões (escrita).
- Lacunas: leituras de submissões/avaliações/perfis (SEC-02, SEC-05).

## 4. Isolamento entre empresas e instituições
- Empresas: isoladas nas escritas e na visão de candidaturas/entrevistas (empresa vê só as suas) [PR #4].
- Instituições: **não há isolamento** — não existe vínculo instituição↔estudante; qualquer usuário `INSTITUTION` vê o dashboard global de toda a plataforma e a lista geral de submissões.

## 5. IDOR / BOLA
- Corrigidos no PR #4: candidaturas, entrevistas, currículos, `PUT /companies/{id}`, desafios.
- Abertos: SEC-02 (submissões/avaliações), SEC-05 (perfis). IDs são UUID v4 (dificulta enumeração, mas listagens por desafio expõem IDs de estudantes).

## 6. Dados pessoais
- `UserResponse` expõe e-mail só para o próprio usuário e ADMIN.
- `StudentProfileResponse` expõe nome, curso, instituição, skills e nota para qualquer autenticado (SEC-05).
- Submissões contêm relatos pessoais (STAR) — SEC-02.
- Sem política de consentimento ou termos.

## 7. Validação de entradas
- Bean Validation nos DTOs principais; erros 400 padronizados [PR #4].
- Faltam: tamanho máximo em campos `TEXT` (situation/task/action/result, description), formato de URL, normalização de skills (case), limites de paginação (`size` sem teto — NOT_VERIFIED se o Spring Data aplica o default de 2000).

## 8. Secrets
- Segredos via env (`JWT_SECRET`, `OPENAI_API_KEY`, `DB_PASSWORD`, `ADMIN_*`). Defaults de desenvolvimento embutidos (SEC-03). JWT secret também aparece no `docker-compose.yml` comentado.
- Sem integração com cofre de segredos.

## 9. Upload de arquivos
- Não existe upload (nenhum `MultipartFile`). Currículo é apenas URL. Sem risco de upload hoje; será necessário para o Interview Studio (áudio/vídeo) e currículos.

## 10. Exclusão e retenção
- Usuário: só desativação. Estudante: exclusão física do perfil + submissões [PR #5]. Empresa: exclusão física que falha com dependências. Candidaturas/entrevistas/currículos: exclusão física sem histórico.
- Sem política de retenção, anonimização ou exportação (SEC-15).

## 11. Auditoria
- Ver SEC-09. Logs de request (`RequestLoggingFilter`) registram método, URI, status e tempo, sem usuário.

## 12. Endpoints administrativos
- `/users/**` administrativos protegidos por `hasRole('ADMIN')`; `POST /evaluations/.../evaluate` ADMIN; `DELETE /companies/{id}` e `DELETE /students/{id}` ADMIN.
- Actuator e Swagger públicos (SEC-06, SEC-12).
