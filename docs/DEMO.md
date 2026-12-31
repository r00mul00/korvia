# Roteiro de demonstração — Korvia

Roteiro para apresentar o projeto em uma conversa de 10 a 15 minutos. Pressupõe a instalação do README concluída, com backend em `http://localhost:8080` e frontend em `http://localhost:5173`.

## Preparação (uma vez)

1. Crie duas contas pelo cadastro: uma para quem gerencia (por exemplo, `ana@exemplo.test`) e outra para quem executa (`bruno@exemplo.test`). Use senhas próprias; não há senha padrão.
2. Entre como a primeira conta e crie um projeto, por exemplo **Lançamento Korvia**.
3. Adicione a segunda conta como membro. Pela API, em `POST /api/projects/{id}/members`, ou pela interface, na tela do projeto.
4. Crie algumas tarefas em colunas diferentes do Kanban. Inclua uma com prazo anterior a hoje, para o indicador de atrasada aparecer.

## Roteiro

| Tempo | O que mostrar | O que dizer |
|---|---|---|
| 1 min | Login e lista de projetos. | Acesso com JWT: o access token fica em memória e o refresh token em cookie `HttpOnly`. |
| 2 min | Quadro Kanban. Mover uma tarefa para a coluna seguinte. Tentar pular colunas. | As transições são validadas no servidor. Pular colunas responde 409, com a origem e o destino na mensagem. |
| 2 min | Comentário na tarefa, feito pela segunda conta. Depois, a primeira conta abre o menu **Notificações**. | Quem comenta não recebe aviso do próprio comentário. Quem está envolvido recebe um aviso. |
| 2 min | Histórico da tarefa pela API: `GET /api/tasks/{id}/history`. | Cada alteração tem ator e horário. O histórico não guarda descrições nem comentários, e o banco recusa alterações nos registros. |
| 2 min | Dashboard pela API: `GET /api/dashboard?projectId=...`. | Indicadores: projetos ativos, tarefas por status, atrasadas, concluídas no período e prioridade. Projetos arquivados ficam fora. |
| 2 min | Documentação interativa em `http://localhost:8080/swagger-ui.html`. | Todas as rotas estão documentadas, com os mesmos erros padronizados. |
| 2 min | Testes: `./mvnw test` no backend e `npm test` no frontend. | 141 testes de backend, com PostgreSQL real, e 29 de frontend. O CI roda os mesmos comandos a cada push. |

## Exemplos de chamadas

Substitua `TOKEN` pelo access token devolvido por `POST /api/auth/login`:

```bash
# Indicadores do dashboard, últimos 30 dias
curl -H "Authorization: Bearer TOKEN" "http://localhost:8080/api/dashboard"

# Histórico de um projeto, do mais recente para o mais antigo
curl -H "Authorization: Bearer TOKEN" "http://localhost:8080/api/projects/PROJECT_ID/history"
```

## Pontos de atenção para a conversa

- **Limite de tentativas de login** existe desde a Etapa 11 (D65): 5 falhas por conta ou 30 por endereço em 15 min, com resposta 429. O contador é em memória.
- **Não há tela de dashboard nem de histórico.** Os indicadores e o histórico estão disponíveis pela API e pela documentação interativa. As telas ficam para uma próxima etapa, se houver interesse.
- **Não há Docker.** Decisão D09: o PostgreSQL é instalado localmente, e o CI usa um serviço PostgreSQL do próprio GitHub Actions.
