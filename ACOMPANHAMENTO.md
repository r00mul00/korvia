clv# Acompanhamento do desenvolvimento — Korvia

> Este arquivo é atualizado ao final de cada etapa. Um item só é marcado como concluído quando há evidência (comando executado, teste passando ou validação manual descrita).

## 0. Onde paramos

**Etapa atual:** Etapa 11 — Qualidade e entrega (**implementada**, aguarda revisão, 2026-12-30). A Etapa 10 está aprovada. Pendências na própria etapa: execução do CI no GitHub e instalação do zero. O limite de tentativas de login foi implementado nesta sessão (D65).

**Evidência:** `mvnw test` com 62 testes passando (2 da Etapa 1, 9 da Etapa 2, 29 da Etapa 3, 22 da Etapa 4). Detalhes na Sessão 06.

**Revalidação (2026-12-27, Etapa 7):** `backend\mvnw.cmd test`: 112 testes, 0 falhas, `BUILD SUCCESS`, com o PostgreSQL do Korvia (porta 5434) iniciado manualmente com `pg_ctl`. `npm test`: 23 testes passando; `npm run typecheck` e `npm run build`: ok.

**Validação no navegador (2026-12-27, Etapa 7):** backend (8080) e Vite (5173) reais, com usuário `etapa7@korvia.test` criado pela API (banco de desenvolvimento). Verificado: criar comentário (aparece com autor e data); editar (exibe selo "editado"); excluir com confirmação em duas etapas (lista volta ao estado vazio); projeto arquivado exibe o aviso "Somente leitura" e oculta formulário, Editar e Excluir. A Etapa 7 segue aguardando revisão.

**Etapa 8 (notificações):** implementada no backend, com `mvnw test` em 118 testes, 0 falhas (`BUILD SUCCESS`). Interface no cabeçalho implementada e validada no navegador (2026-12-30). Aprovada pelo responsável em 2026-12-30.

**Próxima ação:** revisar a Etapa 11. Depois do push, conferir a execução do CI no GitHub e testar a instalação do zero com PostgreSQL novo.

**Decisão tomada:** access token em memória e refresh token em cookie `HttpOnly` (D29). O backend já foi ajustado. O frontend seguirá isso na Etapa 6.

---

## 1. Visão geral do projeto

- [x] Repositório criado no GitHub (privado) e sincronizado com o Git local, branch `main`.
- [x] Escopo do MVP definido (módulos A a H do documento de especificação).
- [x] Stack e versões definidas (ver `docs/DECISOES.md`, D03 a D05).
- [x] Identidade visual proposta: corvo em grafite (rascunho em `docs/assets/korvia-logo.svg`, D06).
- [x] Estrutura de pastas definida (monorepo: `backend/`, `frontend/`, `docs/`).
- [ ] Critérios de aceite de cada etapa aprovados pelo responsável pelo projeto.

**Status geral:** Em andamento (Etapa 0 concluída)

**Data de início:** 2026-12-17

**Previsão de conclusão:** a definir

**Repositório GitHub:** https://github.com/r00mul00/korvia (privado)

---

## 2. Etapas e checklists

### ETAPA 0 — PREPARAÇÃO — ✅ concluída (aguarda aprovação)

- [x] Verificar ferramentas instaladas. *(Git 2.55, JDK 21.0.13, Node 26.13, npm 11.20, Docker 29.9.3 instalados. Maven e psql ausentes, ver seção 5.)*
- [x] Criar repositório Git. *(`git init -b main` em `D:\Korvia`.)*
- [x] Definir estrutura monorepo. *(pastas `backend/`, `frontend/`, `docs/`.)*
- [x] Definir versões das dependências. *(D03 a D05 em `docs/DECISOES.md`.)*
- [x] Criar README inicial. *(`README.md`.)*
- [x] Criar .gitignore. *(`.gitignore`: segredos, IDEs, Maven, Node, Docker.)*
- [x] Criar .env.example. *(`.env.example`, somente valores de exemplo.)*
- [x] Registrar decisões arquiteturais. *(`docs/DECISOES.md`.)*

**Critério de aceite:** Repositório organizado, ferramentas verificadas e decisões documentadas.

**Evidências e observações:**
- Estrutura criada e arquivos presentes na raiz (`README.md`, `.gitignore`, `.env.example`, `ACOMPANHAMENTO.md`).
- Verificação de versões feita por pesquisa: Spring Boot 3.x sem suporte open source (ver D03).
- Nenhum commit feito: aguardando sua autorização para o primeiro commit.

---

### ETAPA 1 — FUNDAÇÃO DO BACKEND — ✅ concluída (exceto Docker Compose, por decisão D09)

- [x] Criar projeto Spring Boot. *(Spring Boot 4.2.0, `backend/`.)*
- [x] Configurar Java 21. *(`java.version` 21, JDK 21.0.13.)*
- [x] Adicionar dependências. *(webmvc, validation, data-jpa, flyway, actuator, postgresql; testes com starters de teste do Boot.)*
- [x] Configurar PostgreSQL. *(instância dedicada na porta 5434, banco `korvia`, usuário `korvia_user`; D10.)*
- [ ] ~~Configurar Docker Compose.~~ *Não aplicável: Docker fora do escopo (D09).*
- [x] Configurar Flyway. *(`V1__baseline.sql` aplicada com sucesso.)*
- [x] Criar endpoint de health check. *(`GET /actuator/health`, detalhes ocultos.)*
- [x] Configurar perfis de ambiente. *(`dev` e `test`; configuração comum em `application.yml`.)*
- [x] Validar execução local. *(`mvnw test`: 2 testes, 0 falhas.)*

**Critério de aceite:** Aplicação inicia, conecta ao banco e migrations são executadas. **Atendido**, validado pelos testes de integração `HealthAndMigrationIntegrationTest`.

**Evidências e observações:**
- Comando executado: `backend\mvnw.cmd test` na pasta `backend/`. Resultado: `Tests run: 2, Failures: 0, Errors: 0`, `BUILD SUCCESS`.
- Migration aplicada: `Successfully applied 1 migration to schema "public", now at version v1`.
- Aviso do Mockito sobre agente em futuras versões do JDK: não bloqueia; pendência na seção 5.

---

### ETAPA 2 — MODELAGEM E PERSISTÊNCIA — ✅ concluída (aguarda revisão)

- [x] Criar entidade User. *(`user/User.java`, e-mail normalizado em minúsculas.)*
- [x] Criar entidade Project. *(`project/Project.java`, com `@Version` e arquivamento por status.)*
- [x] Criar entidade ProjectMember. *(`project/ProjectMember.java`, papel por projeto.)*
- [x] Criar entidade Task. *(`task/Task.java`, com invariante de conclusão.)*
- [x] Criar enums. *(`UserRole`, `ProjectStatus`, `ProjectRole`, `TaskStatus`, `TaskPriority`, gravados como texto.)*
- [x] Criar migrations. *(`V2__create_users.sql`, `V3__create_projects.sql`, `V4__create_tasks.sql`.)*
- [x] Criar repositories. *(`UserRepository`, `ProjectRepository`, `ProjectMemberRepository`, `TaskRepository`.)*
- [x] Definir índices e restrições. *(UNIQUE, FK, CHECK e índices compostos e parciais; ver D17 e D20.)*
- [x] Testar relacionamentos e persistência. *(`PersistenceIntegrationTest`, 9 testes.)*

**Critério de aceite:** Estrutura relacional criada por migrations e validada por testes. **Atendido**: o `ddl-auto: validate` confere o schema na inicialização e os testes verificam as restrições diretamente no banco.

**Evidências e observações:**
- Comando executado: `backend\mvnw.cmd test`. Resultado: `Tests run: 11, Failures: 0, Errors: 0`, `BUILD SUCCESS`.
- Migrations aplicadas no `korvia_test`: versão `v4`. O banco de desenvolvimento `korvia` será migrado na próxima inicialização da aplicação.
- Restrições testadas: e-mail duplicado, membro duplicado no mesmo projeto, prazo anterior ao início, tarefa `DONE` sem data de conclusão (testada por SQL direto, contornando o domínio).
- Não incluído nesta etapa, por pertencer a outras etapas: transições de status (Etapa 5), regra de que o responsável seja membro do projeto (Etapa 5) e tabelas de comentários, etiquetas, notificações e auditoria.

---

### ETAPA 3 — AUTENTICAÇÃO E AUTORIZAÇÃO — ✅ concluída (aguarda revisão)

- [x] Implementar cadastro. *(`POST /api/auth/register`, papel USER.)*
- [x] Implementar login. *(`POST /api/auth/login`, mensagem genérica em caso de falha.)*
- [x] Configurar Spring Security. *(`config/SecurityConfig.java`: stateless, CORS restrito, regras de rota.)*
- [x] Implementar estratégia de token ou sessão. *(JWT de 15 min + refresh token rotativo de 7 dias; D22 a D25.)*
- [x] Configurar hash de senha. *(BCrypt.)*
- [x] Implementar papéis globais. *(ADMIN e USER; claim `role` vira `ROLE_<papel>`.)*
- [x] Proteger endpoints. *(Tudo exige login, exceto `/api/auth/**` e health; `GET /api/users` exige ADMIN.)*
- [x] Testar acesso permitido e negado. *(`AuthIntegrationTest`, 19 testes.)*
- [x] Documentar configuração de segurança. *(`docs/SEGURANCA.md`.)*

**Critério de aceite:** Endpoints protegidos e testes comprovam as permissões. **Atendido.**

**Evidências e observações:**
- Comando executado: `backend\mvnw.cmd test`. Resultado: `Tests run: 36, Failures: 0, Errors: 0`, `BUILD SUCCESS`.
- Testes de integração (MockMvc, rede de segurança completa): login, senha errada, usuário inexistente, token ausente, token adulterado, acesso de USER negado (403), acesso de ADMIN permitido, rotação, reuso que revoga sessões, logout e conta inativa.
- Testes unitários (Mockito): falhas de login, reuso, expiração e corrida na renovação.
- Validação manual: aplicação iniciada com o perfil `dev`, migrations V2 a V5 aplicadas no banco `korvia`, health `UP`, `/api/users/me` sem token retorna 401.
- Limitações registradas em `docs/SEGURANCA.md`, seção 8. As principais: sem limite de tentativas de login (Etapa 11), sem endpoint para promover ADMIN, e a decisão de armazenamento do token no frontend (Etapa 6).

---

### ETAPA 4 — PROJETOS E MEMBROS — ✅ concluída (aguarda revisão)

- [x] Criar DTOs de projeto. *(`project/dto/`: criação, edição, resposta, membros.)*
- [x] Implementar criação e consulta. *(`POST`, `GET` lista paginada com filtro de status, `GET /{id}`.)*
- [x] Implementar edição. *(`PUT /{id}`, com `@Version` e trocar responsável.)*
- [x] Implementar arquivamento. *(`DELETE /{id}` arquiva; D33.)*
- [x] Implementar inclusão de membros. *(`POST /{id}/members`.)*
- [x] Implementar remoção de membros. *(`DELETE /{id}/members/{userId}`, inclusive autorremoção.)*
- [x] Validar papéis dentro do projeto. *(OWNER, MANAGER e MEMBER; regras no `ProjectAccess` e no `ProjectMembershipService`.)*
- [x] Aplicar regras de acesso. *(404 sem vínculo; 403 sem papel suficiente; 409 em estado inválido.)*
- [x] Criar testes unitários e de integração. *(`ProjectIntegrationTest`, 21 testes; `OptimisticLockingIntegrationTest`, 1 teste.)*

**Critério de aceite:** Projetos e membros são gerenciados respeitando autorização. **Atendido**, com 22 testes específicos desta etapa.

**Evidências e observações:**
- Comando executado: `backend\mvnw.cmd test`. Resultado: `Tests run: 62, Failures: 0, Errors: 0`, `BUILD SUCCESS`.
- Regras de acesso testadas: não-membro (404), membro sem papel para editar ou arquivar (403), gerente que tenta conceder OWNER (403), gerente que tenta remover OWNER (403), membro que tenta remover outro (403).
- Regras de estado testadas: projeto arquivado recusa edição e novos membros (409); último OWNER não pode sair (409); responsável não pode sair sem substituto (409); membro duplicado (409); responsável fora do projeto (400).
- Concorrência: duas transações reais editam o mesmo projeto, e a segunda é recusada (teste no nível JPA).
- Não coberto ainda: o mapeamento desse conflito para HTTP 409 em uma requisição real com duas chamadas simultâneas. O handler existe, mas só foi testado no nível JPA.
- Não incluído nesta etapa: progresso do projeto (Etapa 10, D39), desarquivar e log de auditoria (Etapa 9).

---

### ETAPA 5 — GERENCIAMENTO DE TAREFAS — ✅ concluída (aguarda revisão)

- [x] Implementar criação de tarefas. *(`POST /api/projects/{id}/tasks`, nasce em BACKLOG com criador registrado.)*
- [x] Implementar consulta de tarefas. *(`GET /api/tasks/{id}` e listagem paginada do projeto.)*
- [x] Implementar edição e arquivamento. *(`PUT /api/tasks/{id}`; `DELETE` arquiva, só criador ou gerente.)*
- [x] Implementar atribuição de responsável. *(`PATCH /api/tasks/{id}/assignee`; precisa ser membro ativo.)*
- [x] Implementar prioridades. *(LOW, MEDIUM, HIGH, CRITICAL; filtro e edição.)*
- [x] Implementar prazos. *(`dueDate` opcional; campo `overdue` calculado na resposta.)*
- [x] Implementar filtros e pesquisa. *(status, prioridade, responsável e título sem diferenciar maiúsculas; `%` e `_` tratados como texto.)*
- [x] Implementar paginação e ordenação. *(ordenação só por título, prazo, criação e atualização, D37.)*
- [x] Validar transições de status. *(tabela completa em `TaskStatus`, D40; pulo de coluna responde 409.)*
- [~] Implementar controle otimista de concorrência. *(`@Version` presente e incrementa a cada edição, testado. **Falta** o teste de conflito entre duas transações, que existe para projetos e ainda não foi escrito para tarefas.)*
- [x] Criar testes das regras de negócio. *(`TaskStatusTransitionTest`, 24 testes puros; `TaskIntegrationTest`, 19 testes de API.)*

**Critério de aceite:** Tarefas são criadas, movidas e filtradas, com regras de transição validadas no backend. **Atendido**, exceto o teste de conflito de concorrência de tarefas (pendência listada abaixo).

**Evidências e observações:**
- Comando executado: `backend\mvnw.cmd test`. Resultado: `Tests run: 105, Failures: 0, Errors: 0`, `BUILD SUCCESS`.
- Regras de acesso: não-membro recebe 404 (a tarefa "não existe" para ele); membro que não é criador nem gerente recebe 403 ao arquivar.
- Regras de estado: tarefa ou projeto arquivado recusa edição (409); responsável fora do projeto ou desativado recusa (400).
- Problemas encontrados e corrigidos: (1) título nulo chegava ao Postgres sem tipo e gerava `lower(bytea)`; o service agora sempre envia um padrão (`%` quando não há filtro). (2) testes de pesquisa enviavam `%` e acentos na URL e davam lista vazia; passei a usar `.param(...)`, que é o correto para testar filtros.
- Pendências: teste de conflito de concorrência para tarefas; a mesma pendência de HTTP 409 ponta a ponta da Etapa 4.

**Critério de aceite:** Tarefas funcionam com regras de negócio e autorização no backend.

**Evidências e observações:**

---

### ETAPA 6 — QUADRO KANBAN — ✅ concluída (aguarda revisão)

**Escopo ampliado:** o Kanban não funciona sem login, e o frontend ainda não existia. Por isso esta etapa também inclui a base do Vite, login, cadastro, lista de projetos e o cliente de API com renovação de sessão (D44 a D48).

- [x] Criar layout de colunas. *(cinco colunas na ordem do fluxo, com cor semântica suave.)*
- [x] Carregar tarefas por status. *(uma consulta por coluna, com o filtro `status` do backend.)*
- [x] Criar cartões. *(título, prioridade, prazo com alerta de atraso, responsável.)*
- [x] Implementar movimentação entre colunas. *(arrastar e soltar, e menu em cada cartão.)*
- [x] Integrar alteração de status com a API. *(`PATCH /api/tasks/{id}/status`.)*
- [x] Tratar falhas na atualização. *(a tela volta ao estado anterior e mostra a mensagem do servidor; depois recarrega as colunas.)*
- [x] Adicionar alternativa acessível ao arrastar e soltar. *(menu "Mover para…" em cada cartão, com rótulo acessível.)*
- [x] Aplicar cores semânticas suaves. *(BACKLOG cinza, TODO azul, IN_PROGRESS âmbar, IN_REVIEW roxo, DONE verde; resto neutro.)*
- [x] Validar responsividade. *(verificado em 400 px: colunas com rolagem horizontal.)*

**Critério de aceite:** Movimentações persistem no backend e respeitam as regras de transição. **Atendido**: a movimentação sobreviveu a um recarregamento da página, e uma transição recusada pelo servidor foi exibida com a mensagem dele.

**Evidências e observações:**
- Comandos: `npm run typecheck` (ok), `npm test` (19 testes passando: 14 de regras do quadro e 5 do cliente de API), `npm run build` (ok).
- Teste de ponta a ponta no navegador, com backend e Vite reais: login, lista de projetos, quadro, movimentação pelo menu, movimentação por arrastar e soltar, persistência após recarregar, e recusa do servidor (409) com reversão da tela.
- Teste de responsividade feito dentro de um iframe de 400 px, porque a janela do navegador não redimensionou.
- Problema encontrado e corrigido: o arrastar não movia a tarefa. Em `handleDrop` a referência da tarefa era zerada antes da validação, que a lia. Corrigido capturando a tarefa antes.
- Limitação: o arrastar com mouse de verdade não pôde ser automatizado. Os eventos de arrastar foram disparados por script. Vale confirmar com o mouse no seu navegador.
- Não validado: navegação só com teclado pelo menu do cartão (o componente é um `select` nativo, então deve funcionar, mas não foi testado).
- Pendências: teste de conflito de concorrência para tarefas (Etapa 5); HTTP 409 ponta a ponta de projetos (Etapa 4); criação de tarefa e detalhes pela interface ficam para a Etapa 7 ou 8, conforme o planejamento.

---

### ETAPA 7 — COMENTÁRIOS E COLABORAÇÃO — 🟡 implementada (aguarda validação no navegador)

- [x] Implementar criação de comentários. (`comment/CommentService`, `POST /api/tasks/{id}/comments`)
- [x] Implementar listagem por tarefa. (`GET /api/tasks/{id}/comments`, paginada, mais antigos primeiro)
- [x] Exibir autor e data. (`CommentResponse` com `authorName`; interface mostra data e marca "editado")
- [x] Implementar regras de edição e exclusão. (edição só pelo autor; exclusão pelo autor ou gerente/responsável; tarefa e projeto ativos)
- [x] Atualizar interface após novos comentários. (`frontend/src/comments/TaskCommentsPanel.tsx`; a interface não oferece exclusão ao gerente, só ao autor)
- [x] Criar testes de autorização. (`CommentIntegrationTest`, 7 testes)

**Evidências e observações:**
- Migration `V6__create_task_comments.sql`.
- `mvnw test` (backend completo): 112 testes, 0 falhas.
- `npm test` (frontend): 23 testes, 0 falhas; `npm run typecheck` e `npm run build`: ok.
- **Pendente:** validação no navegador com backend e Vite reais. A extensão do Chrome não estava conectada nesta sessão, então a interface de comentários ainda não foi vista rodando. Backend e Vite foram iniciados para o teste e depois encerrados.
- **Pendente:** teste de concorrência em comentários (não previsto nesta etapa).

**Critério de aceite:** Usuários autorizados colaboram nas tarefas e o histórico é consistente.

**Evidências e observações:**

---

### ETAPA 8 — NOTIFICAÇÕES — ✅ concluída e aprovada (2026-12-30)

- [x] Criar entidade de notificações. *(`notification/Notification.java`, tipos em `NotificationType`.)*
- [x] Criar migration. *(`V7__create_notifications.sql`.)*
- [x] Notificar atribuição de tarefa. *(novo responsável, exceto quem atribuiu; só quando o responsável muda. D51.)*
- [x] Notificar comentários relevantes. *(responsável e criador da tarefa, exceto o autor. D51.)*
- [x] Criar alerta de prazo próximo. *(tarefa aberta com prazo hoje ou amanhã; agendador diário às 08:00, configurável por `korvia.notifications.due-check-cron`. D52.)*
- [x] Listar notificações. *(`GET /api/notifications`, com `unreadOnly`; `GET /api/notifications/unread-count`.)*
- [x] Marcar como lida. *(`PATCH /api/notifications/{id}/read`, idempotente; outro usuário recebe 404.)*
- [x] Evitar duplicidade. *(índice único (destinatário, chave) com `ON CONFLICT DO NOTHING`. D53.)*
- [x] Testar geração e leitura. *(`NotificationIntegrationTest`, 6 testes.)*

**Critério de aceite:** Notificações internas são geradas e consultadas corretamente. **Atendido no backend**, com testes.

**Evidências e observações:**
- Comando executado: `backend\mvnw.cmd test`. Resultado: `Tests run: 118, Failures: 0, Errors: 0`, `BUILD SUCCESS`, com o PostgreSQL do Korvia (porta 5434) iniciado com `pg_ctl`.
- Problema encontrado e corrigido: `NotificationNotFoundException` não tinha handler, então a resposta 404 virava erro de servidor. Passou a ser mapeada junto de `CommentNotFoundException`.
- Interface (frontend): menu "Notificações" no cabeçalho, com contador de não lidas (atualizado a cada minuto), lista e "Marcar como lida". Verificação: `npm run typecheck` ok, `npm test` com 29 testes passando, `npm run build` ok.
- **Validação no navegador (2026-12-30), backend e Vite reais:**
  - Bruno (responsável) entrou e viu o contador em 2: aviso de atribuição feito pela Ana e aviso de prazo (tarefa vence amanhã). Painel com os textos corretos.
  - "Marcar como lida" zerou um item e o contador caiu para 1.
  - Bruno comentou "Relatório revisado, pode seguir?" (acentos corretos). Ele não recebeu aviso do próprio comentário.
  - Ana (criadora) entrou e viu "Bruno Teste comentou…"; marcou como lida e o contador zerou.
  - Conferido pela API: o aviso de prazo foi criado uma única vez, apesar do agendador rodar a cada minuto nesta sessão. A Ana não recebeu aviso de prazo.
  - Console do navegador sem erros.
  - Etapa 8 aprovada pelo responsável em 2026-12-30.
- Limitação: a notificação não guarda o título da tarefa (decisão de privacidade, D53). A lista mostra só os 8 primeiros caracteres do `taskId`, sem link para a tarefa, porque o link exige o id do projeto, que a notificação não guarda.

---

### ETAPA 9 — AUDITORIA — ✅ concluída e aprovada (2026-12-30)

- [x] Criar entidade de auditoria. *(`audit/AuditEvent.java`, ações em `AuditAction`.)*
- [x] Criar migration. *(`V8__create_audit_events.sql`.)*
- [x] Registrar criação e edição de projetos. *(`PROJECT_CREATED`, `PROJECT_UPDATED`, `PROJECT_ARCHIVED`.)*
- [x] Registrar alterações de tarefas. *(`TASK_CREATED`, `TASK_UPDATED`, `TASK_ARCHIVED`.)*
- [x] Registrar mudanças de responsável e status. *(`TASK_STATUS_CHANGED` com valores; `TASK_ASSIGNEE_CHANGED` sem valores, D56.)*
- [x] Registrar ator e horário. *(`actor_id` e `occurred_at`, gravados por evento.)*
- [x] Proteger registros contra alteração indevida. *(Sem métodos de alteração na API; gatilho no banco recusa UPDATE e DELETE, D54.)*
- [x] Garantir que dados sensíveis não sejam registrados. *(Descrições e comentários ficam de fora, D56; teste confere que o texto não aparece no histórico.)*
- [x] Criar endpoint de histórico. *(`GET /api/projects/{id}/history` e `GET /api/tasks/{id}/history`.)*

**Critério de aceite:** Ações relevantes são rastreáveis e registros não expõem dados sensíveis.

**Evidências e observações:**

- `mvnw test` com **124 testes, 0 falhas** (`BUILD SUCCESS`). Seis deles são da auditoria (`AuditIntegrationTest`): registro de criação e edição, ausência de conteúdo sensível, status e responsável com ator e horário, nada registrado quando o valor é o mesmo, 404 sem acesso, ordenação inválida (400) e bloqueio de UPDATE/DELETE por SQL direto.
- **Correção em teste anterior:** `AuthIntegrationTest.tamperedAccessTokenIsRejected` falhava em cerca de 3% das execuções. Trocava o último caractere da assinatura, que tem bits de preenchimento, e o token continuava válido. O teste agora altera o primeiro caractere da assinatura. Não é mudança de comportamento da aplicação.
- Etapa somente de backend: o plano não prevê tela de histórico. Fica para revisão se você quiser vê-la no frontend.
- Não validada no navegador ainda.

---

### ETAPA 10 — DASHBOARD — ✅ concluída e aprovada (2026-12-30)

- [x] Definir fórmulas dos indicadores. *(D58: escopo, fórmulas e período.)*
- [x] Implementar total de projetos ativos. *(`activeProjects`.)*
- [x] Implementar tarefas por status. *(`tasksByStatus`, todas as colunas, inclusive zero.)*
- [x] Implementar tarefas atrasadas. *(`overdueTasks`: em aberto, com prazo anterior a hoje.)*
- [x] Implementar tarefas concluídas por período. *(`completedInPeriod`, pela data de conclusão.)*
- [x] Implementar distribuição por prioridade. *(`openTasksByPriority`: só tarefas em aberto.)*
- [x] Criar filtros por projeto e período. *(`GET /api/dashboard?projectId=&from=&to=`.)*
- [x] Validar resultados com dados de teste. *(`DashboardIntegrationTest`.)*

**Critério de aceite:** Indicadores refletem os dados persistidos e informam o período analisado.

**Evidências e observações:**

- `mvnw test` com **129 testes, 0 falhas** (`BUILD SUCCESS`). Cinco são do dashboard: indicadores com dados controlados (projeto arquivado e tarefa arquivada fora da conta), filtro por projeto com 404 sem acesso, isolamento entre usuários, período que afeta só as concluídas e validação de período (400).
- Período padrão: últimos 30 dias, incluindo hoje. Máximo: 366 dias. Início maior que fim responde 400.
- Somente backend, como as etapas 8 e 9. Não há tela de dashboard no plano; fica para revisão.
- Não validado no navegador ainda.

---

### ETAPA 11 — QUALIDADE E ENTREGA — 🟡 implementada (aguarda revisão)

- [x] Completar testes unitários. *(Período do dashboard, escape de busca e regra de datas, além dos existentes. Total de frontend: 29.)*
- [x] Completar testes de integração. *(`ErrorHandlingIntegrationTest`: 404, 405, erro genérico sem detalhe técnico, documentação da API.)*
- [x] Configurar Swagger/OpenAPI. *(springdoc 3.2.0, em `/swagger-ui.html`. D62.)*
- [x] Configurar logs estruturados. *(Perfil `prod` com formato ECS. Desenvolvimento segue legível. D63.)*
- [x] Configurar tratamento global de exceções. *(Rede de segurança para erros não previstos, sem vazar detalhe. D64.)*
- [x] Revisar segurança e permissões. *(Revisão em `docs/SEGURANCA.md`, seção 9. Dois itens corrigidos. Limite de tentativas de login implementado em D65: 5 falhas por conta e 30 por endereço, em 15 min, com 429 e `Retry-After`.)*
- [x] Configurar Docker Compose completo. *(Não aplicável: Docker fora do escopo, D09. Registrado como D61.)*
- [~] Configurar GitHub Actions. *(`.github/workflows/ci.yml`, com backend e frontend. **Ainda não executado no GitHub**: só depois do push. O YAML não pôde ser validado localmente.)*
- [x] Criar README final. *(Instalação, testes, estrutura e primeiro administrador.)*
- [x] Adicionar imagens reais da aplicação. *(Três capturas em `docs/assets/screenshots/`, com dados de demonstração.)*
- [~] Validar instalação seguindo o README. *(Clone limpo do commit: backend com 141 testes e frontend com typecheck, 29 testes e build, todos passando. **Não foi testada a criação do banco do zero** em uma máquina sem o PostgreSQL já configurado.)*
- [x] Preparar demonstração do projeto. *(`docs/DEMO.md`, com roteiro e exemplos de chamadas.)*

**Critério de aceite:** Outra pessoa consegue configurar, executar e testar o projeto seguindo a documentação.

**Evidências e observações:**

- `mvnw test`: **148 testes, 0 falhas** (`BUILD SUCCESS`) após o limite de login (141 anteriores, mais 6 unitários de `LoginThrottleTest` e 1 de integração). Clone limpo do commit `b2d8743`: 141 testes.
- Frontend no clone limpo: `npm ci`, `npm run typecheck`, `npm test` (29 testes) e `npm run build`, todos com código de saída 0.
- Capturas tiradas no navegador, com backend e Vite locais e dados de demonstração criados pela API no banco de desenvolvimento.
- Pendências desta etapa: execução do CI no GitHub; teste de instalação do zero com PostgreSQL novo.

---

## 3. Registro de sessões de desenvolvimento

### Sessão 01

- **Data:** 2026-12-17
- **Etapa trabalhada:** 0 — Preparação
- **Objetivo:** verificar ferramentas, criar a estrutura do repositório, registrar decisões técnicas e criar o acompanhamento.
- **Arquivos criados:** `.gitignore`, `.env.example`, `README.md`, `ACOMPANHAMENTO.md`, `docs/DECISOES.md`, `docs/assets/korvia-logo.svg`.
- **O que foi concluído:** itens 1 a 8 da Etapa 0. Pesquisa de versões estáveis (Spring Boot, Vite, React).
- **Testes executados e resultados:** verificação de versões das ferramentas (ver seção 5). Não há código de aplicação ainda, portanto não há testes.
- **Problemas encontrados:** Docker Desktop instalado mas não iniciado; Maven e psql não instalados; Spring Boot 3.x sem suporte open source.
- **Decisões técnicas:** D01 a D08 em `docs/DECISOES.md`.
- **Próxima ação:** aprovação da Etapa 0 e início da Etapa 1.

---

### Sessão 02

- **Data:** 2026-12-17
- **Etapa trabalhada:** 1 — Fundação do backend
- **Objetivo:** criar o backend Spring Boot, configurar PostgreSQL, Flyway, perfis e health check, sem Docker.
- **Arquivos criados ou alterados:** `backend/pom.xml`, `backend/src/main/resources/application.yml`, `application-dev.yml`, `application-test.yml`, `db/migration/V1__baseline.sql`, `backend/src/test/java/com/korvia/backend/HealthAndMigrationIntegrationTest.java`, `.env` (local, ignorado), `.env.example` (atualizado), `docs/DECISOES.md`, `ACOMPANHAMENTO.md`.
- **O que foi concluído:** projeto Spring Boot 4.2.0 compilando; instância PostgreSQL dedicada na porta 5434 com usuário e dois bancos; perfis `dev` e `test`; migration `V1`; health check.
- **Testes executados e resultados:** `backend\mvnw.cmd test`: 2 testes, 0 falhas, 0 erros, `BUILD SUCCESS`.
- **Problemas encontrados:** (1) variáveis `DB_*` de outro projeto no ambiente do usuário sobrescreviam o `.env`; resolvido com prefixo `KORVIA_` (D11). (2) Senha do `postgres` da instalação existente era desconhecida; resolvido com instância nova (D10). (3) Testes gerados pelo Spring Initializr dependiam de Testcontainers; removidos (D09).
- **Decisões técnicas:** D03 (atualizada para 4.2.0), D09 a D14.
- **Próxima ação:** aprovar a Etapa 1 e iniciar a Etapa 2.

---

### Sessão 03

- **Data:** 2026-12-18
- **Etapa trabalhada:** 2 — Modelagem e persistência
- **Objetivo:** criar entidades, enums, migrations, repositórios e testes de persistência para usuários, projetos, membros e tarefas.
- **Arquivos criados ou alterados:** migrations `V2`, `V3`, `V4`; `user/` (User, UserRole, UserRepository); `project/` (Project, ProjectMember, ProjectStatus, ProjectRole, repositórios); `task/` (Task, TaskStatus, TaskPriority, TaskRepository); `persistence/PersistenceIntegrationTest.java`; `docs/DECISOES.md` (D15 a D21); `ACOMPANHAMENTO.md`.
- **O que foi concluído:** todos os itens da Etapa 2. Schema validado pelo Hibernate e restrições testadas no banco.
- **Testes executados e resultados:** `backend\mvnw.cmd test`: 11 testes, 0 falhas, 0 erros. A migration `V2` a `V4` foi aplicada no banco de testes.
- **Problemas encontrados:** nenhum bloqueante. Um teste foi escrito com a verificação de `completedAt` lida do cache do JPA (mesma instância), por isso a garantia de persistência real fica no teste de SQL direto.
- **Decisões técnicas:** D15 a D21.
- **Próxima ação:** revisar a Etapa 2 e autorizar a Etapa 3.

---

### Sessão 08 — Etapa 6: frontend e quadro Kanban

- **Data:** 2026-12-19
- **Etapa trabalhada:** 6 — Quadro Kanban (com base do frontend, login e lista de projetos)
- **Arquivos criados:** `frontend/` (package.json, tsconfig, vite.config.ts com proxy `/api`, index.html, `src/api/` cliente com token em memória, `src/auth/`, `src/kanban/` regras e cartões, `src/pages/` login, cadastro, projetos e quadro, `src/components/`, `src/index.css`, testes `board.test.ts` e `client.test.ts`); `docs/DECISOES.md` (D44 a D48); `ACOMPANHAMENTO.md`.
- **Versões instaladas:** React 19.3.1, React Router 7.18.8, TanStack Query 5.108.7, Vite 8.4.4, TypeScript 7.0.2, Vitest 5.1.2. Node 26.13.0.
- **Testes:** `npm test`: 19 passando; `npm run typecheck`: ok; `npm run build`: ok.
- **Validação no navegador:** backend e Vite reais, com usuário e projeto de teste criados pela API.
- **Problemas corrigidos:** arrastar não movia a tarefa (referência zerada antes da validação); `vite.config.ts` precisou de `defineConfig` do Vitest para aceitar a chave `test`.
- **Próxima ação:** revisar a Etapa 6 e autorizar a Etapa 7.

### Sessão 07 — Etapa 5: tarefas

- **Data:** 2026-12-19
- **Etapa trabalhada:** 5 — Gerenciamento de tarefas
- **Objetivo:** criar, consultar, editar, arquivar e atribuir tarefas; validar transições do Kanban; filtrar, pesquisar e ordenar.
- **Arquivos criados ou alterados:** `task/` (TaskStatus, Task, TaskRepository, TaskService, TaskController, TaskFilter, TaskNotFoundException, dto/); `web/GlobalExceptionHandler` (404 de tarefa); testes `TaskStatusTransitionTest` e `TaskIntegrationTest`; ajuste em `PersistenceIntegrationTest` (o caminho até DONE agora passa pelas colunas intermediárias); `docs/DECISOES.md` (D40 a D43); `ACOMPANHAMENTO.md`.
- **Testes executados e resultados:** `backend\mvnw.cmd test`: 105 testes, 0 falhas, 0 erros.
- **Problemas encontrados e corrigidos:** título nulo na consulta (`lower(bytea)`); testes de filtro com caracteres especiais na URL; erro de compilação por import de `Sort.Direction`.
- **Pendências:** teste de conflito de concorrência para tarefas; HTTP 409 ponta a ponta (também da Etapa 4).
- **Próxima ação:** revisar a Etapa 5 e autorizar a Etapa 6.

### Sessão 06 — Etapa 4: projetos e membros

- **Data:** 2026-12-19
- **Etapa trabalhada:** 4 — Projetos e membros
- **Objetivo:** criar, consultar, editar e arquivar projetos; incluir e remover membros; aplicar papéis e regras de acesso.
- **Arquivos criados ou alterados:** `project/` (ProjectService, ProjectMembershipService, ProjectAccess, ProjectController, ProjectMemberController, dto/, exceções, repositórios com consultas de visibilidade); `common/` (CurrentUser, ConflictException, ValidationRuleException); `web/GlobalExceptionHandler` (400, 404, 409 e ordenação); testes `ProjectIntegrationTest` e `OptimisticLockingIntegrationTest`; `docs/DECISOES.md` (D32 a D39); `ACOMPANHAMENTO.md`.
- **O que foi concluído:** todos os itens da Etapa 4.
- **Testes executados e resultados:** `backend\mvnw.cmd test`: 62 testes, 0 falhas, 0 erros.
- **Problemas encontrados e corrigidos durante a etapa:**
  1. Ordenação por campo inexistente gerava erro interno do Hibernate, não o erro de validação esperado. Corrigido com lista branca de campos (D37).
  2. O `@Version` só incrementa no flush, então a resposta da edição saía com a versão antiga. Corrigido com `flush()` antes de montar a resposta.
  3. JSON malformado e parâmetro de tipo errado cairiam em erro 500. Tratados como 400.
- **Pendências desta etapa:** desarquivar projeto (não previsto nos endpoints); teste HTTP ponta a ponta do 409 de concorrência; progresso do projeto (Etapa 10).
- **Próxima ação:** revisar a Etapa 4 e autorizar a Etapa 5.

### Sessão 05 — ajuste do armazenamento de tokens (D29 a D31)

- **Data:** 2026-12-18
- **Etapa trabalhada:** 3 (ajuste) e preparação da Etapa 6
- **Objetivo:** aplicar a recomendação aceita: access token em memória e refresh token em cookie `HttpOnly`.
- **Arquivos alterados:** `AuthController` (cookie em login, refresh e logout); `AuthService` (retorna `IssuedTokens` interno); `TokenResponse` (sem refresh token); `RefreshTokenRequest` removido; `SecurityConfig` (CORS com credenciais); `AuthIntegrationTest` (19 testes, fluxo por cookie); `docs/SEGURANCA.md`; `docs/DECISOES.md`.
- **Testes:** `mvnw test`: 40 testes, 0 falhas. Verificados os atributos do cookie (`HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/auth`), a ausência do refresh token no corpo, o `Max-Age=0` no logout e o CORS para origem permitida e negada.
- **Próxima ação:** revisar a Etapa 3 e autorizar a Etapa 4.

### Sessão 04

- **Data:** 2026-12-18
- **Etapa trabalhada:** 3 — Autenticação e autorização
- **Objetivo:** cadastro, login, renovação e logout com JWT e refresh token rotativo; Spring Security; papéis globais; testes de permissão.
- **Arquivos criados ou alterados:** `pom.xml` (Security e OAuth2 resource server); `application.yml` (bloco `korvia`); `config/` (KorviaProperties, SecurityConfig, SecurityErrorHandler); `auth/` (AuthController, AuthService, TokenService, RefreshToken, RefreshTokenRepository, exceções, `dto/`); `user/` (UserController, UserService, UserResponse, UserNotFoundException, EmailAlreadyRegisteredException); `web/` (ApiError, GlobalExceptionHandler); migration `V5__create_refresh_tokens.sql`; testes `AuthIntegrationTest`, `AuthServiceTest`, `KorviaPropertiesTest`; `docs/SEGURANCA.md`; `docs/DECISOES.md` (D22 a D28); `ACOMPANHAMENTO.md`.
- **O que foi concluído:** todos os itens da Etapa 3, com critério de aceite atendido.
- **Testes executados e resultados:** `backend\mvnw.cmd test`: 36 testes, 0 falhas, 0 erros. Aplicação com perfil `dev` iniciada com sucesso.
- **Problemas encontrados e corrigidos durante a etapa:**
  1. Atualizações em massa do JPA (`UPDATE`) não atualizam entidades já carregadas. Teste de reuso falharia dentro da mesma transação. Corrigido com `clearAutomatically = true`.
  2. Exceção que dispara rollback desfaria a revogação do reuso. Corrigido com `noRollbackFor`.
  3. `ISSUER` precisou ser pública para a configuração de segurança usar.
- **Decisões técnicas:** D22 a D28.
- **Próxima ação:** revisar a Etapa 3 e autorizar a Etapa 4.

---

## 4. Registro de decisões técnicas

Detalhado em [docs/DECISOES.md](docs/DECISOES.md).

---

## 5. Registro de problemas e pendências

| Problema | Etapa | Prioridade | Status | Solução |
|---|---|---|---|---|
| Docker Desktop iniciado por mim no início da sessão (comando `Start-Process`). Pode ainda estar aberto | 1 | Baixa | Pendente | Fechar manualmente, se desejar. Nenhum container foi criado. |
| Docker Compose não será usado | 1 | Média | Resolvido por decisão | D09. Itens correspondentes marcados como não aplicáveis. |
| Instância PostgreSQL do Korvia (porta 5434) não é serviço do Windows: não inicia com o PC | 1 | Média | Aberto | Iniciar antes de rodar os testes: `"C:\Program Files\PostgreSQL\17\bin\pg_ctl.exe" -D "C:\Users\ROMULO\korvia-pgdata" -o "-p 5434" -l "C:\Users\ROMULO\korvia-pgdata\server.log" start`. Parar: trocar `start` por `stop`. Senha do superusuário em `POSTGRES_ADMIN_PASSWORD` no `.env`. |
| Variáveis `DB_USERNAME`, `DB_PASSWORD` e `JWT_SECRET` definidas no ambiente do usuário por outro projeto | 1 | Média | Resolvido | Korvia usa prefixo `KORVIA_` (D11). Variáveis globais não foram alteradas; o usuário pode revisá-las. |
| Maven não instalado no PATH | 1 | Baixa | Resolvido | Uso do Maven Wrapper (`backend\mvnw.cmd`). |
| Mockito avisa sobre agente de inicialização em futuras versões do JDK | 1 | Baixa | Aberto | Não bloqueia. Ao atualizar o JDK, configurar o agente no `pom.xml`. |
| Spring Boot 3.x sem suporte open source | 1 | Alta | Resolvido por decisão | Adotado Spring Boot 4.2.0 (D03). |
| Onde o navegador guarda o access e o refresh token | 6 | Alta | Resolvido | Access token em memória; refresh token em cookie `HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/auth` (D29). Backend ajustado na Etapa 3. Frontend na Etapa 6. |
| Sem limite de tentativas de login (força bruta) | 11 | Média | Resolvido | Limite em memória por conta e por endereço (D65). Reinício zera o contador. |
| Não há endpoint para promover usuário a ADMIN | 4 | Média | Aberto | Primeiro admin criado por SQL: `UPDATE users SET role = 'ADMIN' WHERE email = '...';`. Gestão de usuários pelo admin na Etapa 4 ou 11. |
| Versão exata do React 19 não confirmada | 6 | Baixa | Aberto | Verificar no npm ao iniciar a Etapa 6 (D05). |
| Node 26 instalado; Vite 8 exige Node 20.19+ ou 22.12+ | 6 | Baixa | Aberto | Compatível. Recomendado fixar Node LTS no `engines` do `package.json`. |
| Logo em rascunho | 6 | Baixa | Aberto | Revisão visual do símbolo quando a interface existir. |

---

## 6. Checklist de identidade visual

### Direção geral

- [ ] Interface profissional e corporativa.
- [ ] Fundo branco ou cinza muito claro.
- [ ] Sidebar grafite ou neutra.
- [ ] Cards brancos.
- [ ] Bordas cinza claro.
- [ ] Tipografia consistente e legível.
- [ ] Ícones discretos e padronizados.
- [ ] Botões em tons neutros.
- [ ] Sem gradientes chamativos.
- [ ] Sem excesso de sombras ou cores.

### Kanban

- [ ] Backlog com cinza suave.
- [ ] To Do com azul suave.
- [ ] In Progress com âmbar suave.
- [ ] In Review com roxo suave.
- [ ] Done com verde suave.
- [ ] Cores aplicadas com consistência.
- [ ] Texto com contraste adequado.
- [ ] Status compreensíveis sem depender apenas da cor.

### Usabilidade

- [ ] Layout responsivo.
- [ ] Estados de carregamento.
- [ ] Estados vazios.
- [ ] Mensagens de erro claras.
- [ ] Confirmação de ações destrutivas.
- [ ] Foco visível.
- [ ] Navegação por teclado.
- [ ] Formulários acessíveis.

---

## 7. Definição de pronto por funcionalidade

Uma funcionalidade só é marcada como concluída quando:

- [ ] O fluxo principal funciona.
- [ ] As regras de negócio estão no backend.
- [ ] A autorização foi validada.
- [ ] Entradas inválidas são tratadas.
- [ ] Erros são apresentados de forma compreensível.
- [ ] Existem testes relevantes.
- [ ] A interface apresenta estados de carregamento, sucesso e erro, quando aplicável.
- [ ] A documentação foi atualizada.

---

## 8. Resumo de progresso

| Etapa | Status | Data de conclusão |
|---|---|---|
| 0. Preparação | ✅ Concluída (aguarda aprovação) | 2026-12-17 |
| 1. Fundação backend | ✅ Concluída (Docker Compose fora do escopo, D09) | 2026-12-17 |
| 2. Modelagem | ✅ Concluída (aguarda revisão) | 2026-12-18 |
| 3. Autenticação | ✅ Concluída (aguarda revisão) | 2026-12-18 |
| 4. Projetos e membros | ✅ Concluída (aguarda revisão) | 2026-12-19 |
| 5. Tarefas | ✅ Concluída (aguarda revisão) | 2026-12-19 |
| 6. Quadro Kanban | ✅ Concluída (aguarda revisão) | 2026-12-19 |
| 7. Comentários | ✅ Concluída e aprovada | 2026-12-27 |
| 8. Notificações | ✅ Concluída e aprovada | 2026-12-30 |
| 9. Auditoria | ✅ Concluída e aprovada | 2026-12-30 |
| 10. Dashboard | ✅ Concluída e aprovada | 2026-12-30 |
| 11. Entrega | 🟡 Implementada (aguarda revisão, com pendências de CI e instalação do zero) | 2026-12-30 |

---

**Regra final:** não marcar itens como concluídos apenas com base em código gerado. Validar execução, testes e comportamento real da aplicação.
