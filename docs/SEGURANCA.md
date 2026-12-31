# Configuração de segurança — Korvia

Documento de referência para a Etapa 3. Descreve como a autenticação e a autorização funcionam, e as limitações conhecidas.

## 1. Fluxo de autenticação

| Etapa | Endpoint | O que acontece |
|---|---|---|
| Cadastro | `POST /api/auth/register` | Cria conta com papel `USER`. A senha é guardada como hash BCrypt. |
| Login | `POST /api/auth/login` | Devolve o **access token** (JWT, 15 min) no corpo. Define o **refresh token** (7 dias) em cookie `HttpOnly`. |
| Acesso | Qualquer rota protegida | Cliente envia `Authorization: Bearer <access token>`. O access token fica em memória no frontend. |
| Renovação | `POST /api/auth/refresh` | Lê o refresh token do cookie e devolve um novo access token. O cookie é trocado por um novo (rotação). |
| Logout | `POST /api/auth/logout` | Revoga o refresh token e apaga o cookie. |

## 1.1 Armazenamento no navegador (decisão D29)

| Token | Onde fica | Por quê |
|---|---|---|
| Access token | Memória do JavaScript (variável, não `localStorage`) | Não persiste em disco. Some ao recarregar a página, e aí o frontend renova a sessão pelo cookie. |
| Refresh token | Cookie `korvia_refresh` com `HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/auth` | O JavaScript não consegue ler. Não é enviado em requisições de outros sites nem às rotas de negócio. |

Consequência para o frontend: toda requisição à API usa `credentials: 'include'` e, em desenvolvimento, passa pelo proxy do Vite (D31).

## 2. Tokens

**Access token (JWT)**
- Assinado com HMAC-SHA256 usando `KORVIA_JWT_SECRET`.
- Claims: `sub` (id do usuário), `role` (`ADMIN` ou `USER`), `iss` (`korvia`), `iat`, `exp`.
- Validado pela assinatura, pela expiração e pelo emissor. Não consulta o banco.
- Validade: `KORVIA_JWT_ACCESS_TOKEN_MINUTES` (padrão 15).

**Refresh token**
- 256 bits aleatórios, codificados em Base64 URL.
- No banco fica apenas o hash SHA-256 (tabela `refresh_tokens`). Quem lê o banco não consegue usar os tokens.
- Trafega somente no cookie `HttpOnly`. Não aparece no corpo de nenhuma resposta.
- Validade: `KORVIA_JWT_REFRESH_TOKEN_DAYS` (padrão 7).

## 3. Proteção contra reuso (detecção de roubo)

Cada refresh token só pode ser usado uma vez. Quando um token já revogado é apresentado de novo, o sistema:
1. revoga **todos** os refresh tokens ativos do usuário;
2. recusa a requisição com 401.

A revogação usa um `UPDATE ... WHERE revoked_at IS NULL`. Se duas requisições tentarem usar o mesmo token ao mesmo tempo, só uma consegue revogá-lo.

## 4. Senhas

- Hash com **BCrypt** (fator de custo padrão do Spring).
- Mínimo de 8 caracteres e máximo de 72 (limite do BCrypt).
- A resposta de login errado é sempre `E-mail ou senha inválidos.`, para não revelar quais e-mails existem.

## 5. Papéis e autorização

| Papel | Escopo | Acesso |
|---|---|---|
| `USER` | Global | Perfil próprio, rotas de projetos e tarefas conforme participação (Etapa 4 em diante). |
| `ADMIN` | Global | Tudo que `USER` faz, mais `GET /api/users` (listagem). |

Mapeamento: a claim `role` vira a autoridade `ROLE_<papel>`, usada por `hasRole("ADMIN")`.

Papéis dentro de um projeto (`OWNER`, `MANAGER`, `MEMBER`) ficam em `project_members` e serão aplicados nas etapas seguintes.

## 6. Configuração do Spring Security

- **Stateless:** sem sessão no servidor (`SessionCreationPolicy.STATELESS`).
- **CSRF desligado:** o CSRF explora autenticação por cookie. Aqui o token é enviado manualmente no cabeçalho. Se um dia houver cookie de sessão, esta decisão precisa ser revista.
- **Rotas públicas:** `/api/auth/**`, `/actuator/health` e `/actuator/info`.
- **Demais rotas:** exigem autenticação.
- **Erros:** 401 e 403 seguem o mesmo formato `ApiError` dos demais erros.
- **CORS:** restrito às origens de `KORVIA_CORS_ALLOWED_ORIGINS`, com credenciais liberadas para o cookie (D30). Nunca `*`.
- **Proteção contra CSRF no refresh e no logout:** esses dois endpoints usam cookie, então o risco existe. Ele é reduzido por `SameSite=Strict` (o navegador não envia o cookie em requisição vinda de outro site) e por `Path=/api/auth`. Por isso o CSRF continua desligado para as demais rotas, que usam o cabeçalho `Authorization`.

## 7. Validação de configuração (fail-fast)

A aplicação não sobe se:
- `KORVIA_JWT_SECRET` não estiver definido;
- o segredo tiver menos de 32 caracteres;
- o segredo começar com `substitua`, o texto de exemplo do `.env.example`.

## 8. Limitações conhecidas

| Limitação | Risco | Tratamento previsto |
|---|---|---|
| Limite de tentativas de login em memória (D65): reinício zera o contador e não é compartilhado entre instâncias | Força bruta entre reinícios ou em várias instâncias | Migrar para banco ou cache compartilhado se houver mais de uma instância |
| Não há endpoint para promover usuário a `ADMIN` | Primeiro administrador precisa ser criado por SQL | Gestão de usuários pelo próprio admin (Etapa 4 ou 11) |
| Logout revoga só o refresh token | Access token continua válido até expirar (até 15 min) | Aceito pelo curto prazo. Lista de revogação não é necessária no MVP. |
| Não há recuperação de senha | Usuário sem acesso precisa de intervenção manual | Só será feita se houver serviço de e-mail configurado (fora do MVP) |
| XSS ainda pode usar o access token enquanto a página estiver aberta | Script malicioso faz requisições em nome do usuário durante a sessão | Aceito: validade curta (15 min) e o refresh token não é acessível ao script. Mitigação principal é evitar XSS no frontend (sem `dangerouslySetInnerHTML` com conteúdo não sanitizado). |
| Senha limitada a 72 caracteres | Senhas longas são truncadas pelo BCrypt | Limite aplicado no cadastro e no login |

## 9. Revisão de segurança e permissões (Etapa 11)

Revisão feita sobre o código e os testes de integração. Cada item indica a evidência.

| Item | Resultado | Evidência |
|---|---|---|
| Rotas protegidas exigem token válido | OK. Só `/api/auth/**`, `/actuator/health`, `/actuator/info` e a documentação (`/v3/api-docs`, `/swagger-ui`) são públicas | `SecurityConfig`, testes de autenticação |
| Acesso a projeto, tarefa e comentário sem vínculo responde 404 | OK. Não revela se o recurso existe | `ProjectAccess`, `DashboardIntegrationTest`, `AuditIntegrationTest` |
| Histórico, notificações e dashboard respeitam o escopo do usuário | OK | Testes de isolamento entre usuários |
| Erro inesperado não vaza detalhe técnico | Corrigido nesta etapa. Antes, erros não previstos saíam no formato padrão do Spring. Agora, 500 com mensagem genérica; o detalhe vai só para o log | `GlobalExceptionHandler.handleUnexpected`, `ErrorHandlingIntegrationTest` |
| 404 e 405 não viram 500 | Corrigido nesta etapa: a rede de segurança respeita os erros que o Spring já classifica | `ErrorHandlingIntegrationTest` |
| Registros de auditoria são imutáveis | OK. Sem métodos de alteração na API, e o banco recusa `UPDATE` e `DELETE` | Gatilho da migration `V8`, `AuditIntegrationTest` |
| Conteúdo sensível fora de logs e histórico | OK para descrições e comentários (D56). Senhas e hashes não entram em respostas | `UserResponse`, testes de auditoria |
| Segredos fora do repositório | OK. `.env` ignorado; a aplicação não sobe com segredo fraco (D27). O CI usa valores só para teste, sem uso real | `.gitignore`, `KorviaProperties`, `ci.yml` |
| Documentação da API expõe dados | Não. Descreve as rotas, sem dados reais | `springdoc` |
| Logs em produção | Formato ECS (JSON), via perfil `prod` | `application-prod.yml` |

### Pendências de segurança

| Pendência | Situação | Por que não foi feita agora |
|---|---|---|
| Limite de tentativas de login (rate limiting) | **Implementada (D65)** | 5 falhas por conta e 30 por endereço de origem, em 15 min. Contador em memória. Atrás de proxy, configurar o encaminhamento de IP antes de depender do limite por cliente. |
| Gestão de administradores por tela | Aberta | Promoção é feita por SQL (README). Fora do escopo do MVP. |
