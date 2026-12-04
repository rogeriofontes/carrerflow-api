# 08 — Análise de lacunas para o MVP 1.0

> Base: relatórios 01–07. "MVP 1.0" interpretado como: estudante, empresa e instituição completam seus fluxos principais (ver 04) com segurança mínima de produção. Escopo exato do MVP **NOT_VERIFIED** — não há documento de produto no repositório.

## 1. Situação por área

| Área | Estado atual | Necessário para o MVP | Lacuna |
|---|---|---|---|
| Base técnica (build, testes, config) | `main` não compila os testes; PRs #4/#5 corrigem | Build verde, CI, deploy reprodutível | Merge #4/#5, CI, compose com API |
| Autenticação | Login/registro ok; refresh quebrado | Refresh seguro, recuperação de senha | SEC-01, recuperação de senha |
| Autorização | Propriedade ok nas escritas [PR #4] | Sem BOLA em leituras | SEC-02, SEC-05 |
| Estudante | Perfil, desafios, submissões, avaliação | Fluxo completo até candidatura com currículo | Uma submissão por desafio; ligação currículo/nota na candidatura |
| Avaliação STAR | IA + fallback 5.0 | Avaliação confiável ou claramente pendente | Estado `PENDING/FAILED`, reprocessamento |
| Empresa | Perfil, desafios, vagas [PR #5], matching | Vaga → candidatos → entrevista → decisão | Pipeline por vaga, transições só pela empresa, decisão final |
| Instituição | Só papel + dashboard global | Vínculo de alunos + indicadores próprios | Entidade Instituição, vínculo, dashboard filtrado |
| Entrevistas | Agendamento simples | Agendamento controlado pela empresa | Permissões, estados; Interview Studio é pós-MVP |
| Notificações | Inexistente | E-mail nas transições principais | Módulo de notificações |
| Frontend | Não encontrado | Interface web por perfil | CORS, refresh, contrato estável — NOT_VERIFIED |
| LGPD | Sem consentimento/exclusão de conta | Termos, consentimento, exclusão/exportação | SEC-15 |
| Observabilidade | Actuator público, prometheus 500 | Health protegido, métricas, logs sem DEBUG | SEC-06, TD-11 |

## 2. Bloqueadores (resumo dos P0 do backlog)
1. Merge dos PRs #4 e #5 (o `main` atual permite ADMIN por cadastro e não compila os testes).
2. Refresh token seguro (SEC-01).
3. BOLA em submissões/avaliações (SEC-02).
4. Segredos sem default em produção (SEC-03) e profiles.
5. Candidato não pode alterar status/resultado (SEC-04).
6. CI mínimo (TD-01).
7. CORS para o frontend (SEC-10).

## 3. Riscos
- Sem frontend localizado, o esforço total do MVP é NOT_VERIFIED.
- A IA sem chave degrada silenciosamente para 5.0 — risco de dados de produção enviesados.
- Ausência de testes de autorização: qualquer refatoração pode reabrir IDOR.
