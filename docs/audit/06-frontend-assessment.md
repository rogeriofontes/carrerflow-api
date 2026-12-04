# 06 — Avaliação do frontend

## Resultado: NOT_VERIFIED / NOT_IMPLEMENTED neste repositório

- O repositório `rogeriofontes/carrerflow-api` contém apenas o backend (Spring Boot). Não há `package.json`, `index.html`, `src/app`, `src/pages` ou qualquer código de interface.
- Entre os repositórios acessíveis a esta auditoria, **nenhum repositório de frontend do CareerFlow** foi encontrado (busca por "car" e "flow" retornou só `carrerflow-api`).
- Artefatos de consumo da API presentes: `docs/*.postman_collection.json` e `http/*.http` — servem para teste manual, não são interface de usuário.

## Itens solicitados

| Item | Status |
|---|---|
| Páginas existentes | NOT_VERIFIED |
| Menus | NOT_VERIFIED |
| Rotas | NOT_VERIFIED |
| Componentes reutilizáveis | NOT_VERIFIED |
| Integrações reais com a API | NOT_VERIFIED |
| Dados mockados | NOT_VERIFIED |
| Funcionalidades sem interface | Todas as funcionalidades do backend (ver 02) |
| Problemas de usabilidade | NOT_VERIFIED |
| Responsividade | NOT_VERIFIED |
| Acessibilidade | NOT_VERIFIED |
| Controle de acesso por perfil | NOT_VERIFIED |

## Pré-requisitos do backend para um frontend web (observados no código)

| Pré-requisito | Situação | Evidência |
|---|---|---|
| CORS | **Ausente** — preflight `OPTIONS` retorna 401 | `SecurityConfig` sem `.cors(...)`; verificado |
| Refresh de token | Ausente (`/auth/refresh` não existe) | `AuthController` |
| Formato de paginação estável | `Page` serializado direto (`content`, `pageable`, `totalElements`...); Spring Data 3.3 avisa que esse JSON não é estável | controllers retornam `Page<...>` |
| Listas não paginadas | candidaturas, entrevistas, currículos retornam `List` | `JobApplicationController`, `InterviewController`, `ResumeController` |
| Formato de erro único | Dois formatos: `ErrorResponse{status,error,message,timestamp}` e validação `{status,error,errors{campo:msg},timestamp}` | `GlobalExceptionHandler` |
| Contrato OpenAPI | Disponível em `/api/v1/api-docs` (pode gerar cliente tipado) | `OpenApiConfig` |

> Se o frontend existir em outro repositório, conceda acesso para que esta seção seja auditada.
