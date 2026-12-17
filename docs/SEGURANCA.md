# Configuração de segurança — Korvia

Documento de referência para a Etapa 3. Descreve como a autenticação e a autorização funcionam, e as limitações conhecidas.

## 1. Fluxo de autenticação

| Etapa | Endpoint | O que acontece |
|---|---|---|
| Cadastro | `POST /api/auth/register` | Cria conta com papel `USER`. A senha é guardada como hash BCrypt. |
| Login | `POST /api/auth/login` | Devolve um **access token** (JWT, 15 min) e um **refresh token** (7 dias). |
| Acesso | Qualquer rota protegida | Cliente envia `Authorization: Bearer <access token>`. |
| Renovação | `POST /api/auth/refresh` | Troca o refresh token por um novo par. O antigo é revogado (rotação). |
| Logout | `POST /api/auth/logout` | Revoga o refresh token. |

## 2. Tokens

**Access token (JWT)**
- Assinado com HMAC-SHA256 usando `KORVIA_JWT_SECRET`.
- Claims: `sub` (id do usuário), `role` (`ADMIN` ou `USER`), `iss` (`korvia`), `iat`, `exp`.
- Validado pela assinatura, pela expiração e pelo emissor. Não consulta o banco.
- Validade: `KORVIA_JWT_ACCESS_TOKEN_MINUTES` (padrão 15).

**Refresh token**
- 256 bits aleatórios, codificados em Base64 URL.
- No banco fica apenas o hash SHA-256 (tabela `refresh_tokens`). Quem lê o banco não consegue usar os tokens.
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
- **CORS:** restrito às origens de `KORVIA_CORS_ALLOWED_ORIGINS`. Sem credenciais.

## 7. Validação de configuração (fail-fast)

A aplicação não sobe se:
- `KORVIA_JWT_SECRET` não estiver definido;
- o segredo tiver menos de 32 caracteres;
- o segredo começar com `substitua`, o texto de exemplo do `.env.example`.

## 8. Limitações conhecidas

| Limitação | Risco | Tratamento previsto |
|---|---|---|
| Não há limite de tentativas de login | Ataque de força bruta | Rate limiting na Etapa 11 |
| Não há endpoint para promover usuário a `ADMIN` | Primeiro administrador precisa ser criado por SQL | Gestão de usuários pelo próprio admin (Etapa 4 ou 11) |
| Logout revoga só o refresh token | Access token continua válido até expirar (até 15 min) | Aceito pelo curto prazo. Lista de revogação não é necessária no MVP. |
| Não há recuperação de senha | Usuário sem acesso precisa de intervenção manual | Só será feita se houver serviço de e-mail configurado (fora do MVP) |
| Armazenamento do token no frontend | Token em `localStorage` pode ser lido por script malicioso (XSS) | Decidir na Etapa 6. Preferência: access token em memória e refresh token em cookie `HttpOnly`. |
| Senha limitada a 72 caracteres | Senhas longas são truncadas pelo BCrypt | Limite aplicado no cadastro e no login |
