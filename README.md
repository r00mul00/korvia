# Korvia

<p align="center">
  <img src="docs/assets/korvia-logo.svg" alt="Logotipo da Korvia" width="96" />
</p>

Korvia é uma aplicação web para gestão de projetos, equipes e tarefas. Oferece quadro Kanban, comentários, notificações, auditoria de alterações e dashboard gerencial, com autenticação JWT e controle de acesso por projeto.

## Funcionalidades

| Área | Descrição |
|---|---|
| Acesso | Cadastro e login com JWT. Access token de 15 minutos mantido em memória; refresh token rotativo em cookie `HttpOnly`. O reuso de um refresh token revoga todas as sessões do usuário. Limite de tentativas de login por conta e por endereço, com resposta 429 e `Retry-After`. |
| Projetos | Criação, edição e arquivamento. Membros com papéis (responsável, gerente e membro). Projeto arquivado é somente leitura. |
| Tarefas | Criação, edição, atribuição, movimentação entre colunas do Kanban com transições validadas e arquivamento. Filtros e ordenação. |
| Comentários | Inclusão, edição e exclusão. Somente o autor pode editar. |
| Notificações | Avisos de atribuição, de comentário em tarefa atribuída e de prazo que vence em até um dia. Contador de não lidas no cabeçalho. |
| Auditoria | Histórico de criação, edição e arquivamento de projetos e tarefas, com autor e data. Os registros são somente de leitura, inclusive no banco. |
| Dashboard | Projetos ativos, tarefas por status, tarefas atrasadas, concluídas no período e distribuição por prioridade. Filtros por projeto e por período. |

## Telas

Capturas da aplicação com dados de demonstração.

**Projetos**

![Lista de projetos](docs/assets/screenshots/01-projetos.jpg)

**Quadro Kanban.** Tarefas com prazo vencido são sinalizadas como atrasadas.

![Quadro Kanban](docs/assets/screenshots/02-quadro-kanban.jpg)

**Notificações.** O contador no cabeçalho indica as não lidas.

![Menu de notificações](docs/assets/screenshots/03-notificacoes.jpg)

## Tecnologias

| Camada | Tecnologias |
|---|---|
| Backend | Java 21, Spring Boot 4.2, Spring Security (JWT), Spring Data JPA, Flyway, PostgreSQL, springdoc-openapi |
| Frontend | React 19, TypeScript, Vite 8, React Router, TanStack Query, Vitest |
| Integração contínua | GitHub Actions, com testes de integração contra PostgreSQL real |

A aplicação roda sem Docker: o PostgreSQL é instalado localmente.

## Pré-requisitos

- JDK 21
- PostgreSQL 16 ou 17
- Node.js 22.12 ou superior (exigido pelo Vite 8)
- Git

## Instalação

### 1. Clonar o repositório

```bash
git clone https://github.com/r00mul00/korvia.git
cd korvia
```

### 2. Criar o usuário e os bancos

Conecte como superusuário (por exemplo, `psql -U postgres`) e execute, trocando a senha:

```sql
CREATE USER korvia_user WITH PASSWORD 'troque_esta_senha';
CREATE DATABASE korvia OWNER korvia_user;
CREATE DATABASE korvia_test OWNER korvia_user;
```

O banco `korvia` é o de desenvolvimento. O `korvia_test` é usado pelos testes de integração.

### 3. Configurar as variáveis de ambiente

```bash
cp .env.example .env
```

Edite o `.env`. Ele não é versionado.

- `KORVIA_DB_URL` e `KORVIA_TEST_DB_URL`: ajuste a porta para a do seu PostgreSQL (padrão: `5432`).
- `KORVIA_DB_PASSWORD`: a senha definida no passo 2.
- `KORVIA_JWT_SECRET`: chave aleatória com pelo menos 32 caracteres. Gere com `openssl rand -base64 48` ou, no PowerShell:
  `[Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Maximum 256 }))`

A aplicação não inicia se o segredo estiver ausente, for curto ou ainda contiver o valor de exemplo.

### 4. Iniciar o backend

```bash
cd backend
./mvnw spring-boot:run        # Windows: .\mvnw.cmd spring-boot:run
```

Na primeira execução, o Flyway cria as tabelas. A API responde em `http://localhost:8080`. A saúde do serviço está em `http://localhost:8080/actuator/health`.

### 5. Iniciar o frontend

Em outro terminal:

```bash
cd frontend
npm install
npm run dev
```

Acesse **http://localhost:5173**. O Vite encaminha `/api` ao backend, então não é preciso configurar CORS no uso local.

### 6. Documentação da API

Com o backend em execução, a documentação interativa está em **http://localhost:8080/swagger-ui.html**.

## Testes

```bash
# Backend: testes de integração (banco korvia_test) e unitários
cd backend
./mvnw test                    # Windows: .\mvnw.cmd test

# Frontend: tipos, testes e build de produção
cd frontend
npm run typecheck
npm test
npm run build
```

O workflow `.github/workflows/ci.yml` executa esses comandos a cada push e pull request, com PostgreSQL 17 como serviço.

## Primeiro administrador

O cadastro público cria apenas contas comuns. Para promover uma conta a administrador, execute no banco:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'seu@email.com';
```

Não há tela de gestão de administradores. A limitação está documentada em [docs/SEGURANCA.md](docs/SEGURANCA.md).

## Estrutura do repositório

```
korvia/
├── backend/          API REST organizada por domínio: auth, project, task, comment,
│                     notification, audit, dashboard, user, web, config
├── frontend/         Aplicação React e TypeScript
├── docs/             Decisões técnicas (DECISOES.md), segurança (SEGURANCA.md),
│                     roteiro de demonstração (DEMO.md) e recursos visuais
├── .github/          Pipeline de integração contínua
├── .env.example      Modelo de variáveis de ambiente, sem valores reais
└── README.md
```

## Documentação

- [docs/DECISOES.md](docs/DECISOES.md): decisões técnicas e suas justificativas.
- [docs/SEGURANCA.md](docs/SEGURANCA.md): modelo de autenticação, proteções aplicadas e limitações conhecidas.
- [docs/DEMO.md](docs/DEMO.md): roteiro de demonstração com exemplos de requisições.

## Licença

Todos os direitos reservados. Nenhuma licença de uso, cópia ou distribuição foi concedida.
