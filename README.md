# Korvia

<p align="center">
  <img src="docs/assets/korvia-logo.svg" alt="Símbolo da Korvia: um corvo" width="96" />
</p>

**Korvia** é uma plataforma web para gerenciamento de projetos, equipes e tarefas. Tem quadro Kanban, comentários, notificações, histórico de auditoria e dashboard gerencial.

Projeto de portfólio. O acompanhamento detalhado de cada etapa está em [ACOMPANHAMENTO.md](ACOMPANHAMENTO.md), e as decisões técnicas, com justificativas, em [docs/DECISOES.md](docs/DECISOES.md).

## O que a aplicação faz

| Área | Funcionalidades |
|---|---|
| Acesso | Cadastro e login com JWT. Access token de 15 minutos em memória e refresh token rotativo em cookie `HttpOnly`. Reuso de token revoga as sessões. |
| Projetos | Criar, editar, arquivar. Membros com papéis (responsável, gerente, membro). Projeto arquivado é somente leitura. |
| Tarefas | Criar, editar, atribuir, mover entre colunas do Kanban (transições validadas), arquivar. Filtros e ordenação. |
| Comentários | Comentar, editar e excluir. Somente o autor edita. |
| Notificações | Aviso de atribuição, de comentário em tarefa sua e de prazo que vence em até um dia. Menu no cabeçalho com contador de não lidas. |
| Auditoria | Histórico de criação, edição e arquivamento de projetos e tarefas, com ator e horário. Registros não podem ser alterados nem apagados, nem por SQL direto. |
| Dashboard | Projetos ativos, tarefas por status, atrasadas, concluídas no período e distribuição por prioridade. Filtros por projeto e por período. |

## Telas

Capturas reais da aplicação, com dados de demonstração.

**Projetos**

![Lista de projetos](docs/assets/screenshots/01-projetos.jpg)

**Quadro Kanban.** A tarefa com prazo vencido aparece com o aviso "atrasada".

![Quadro Kanban](docs/assets/screenshots/02-quadro-kanban.jpg)

**Notificações.** O contador no cabeçalho mostra as não lidas.

![Menu de notificações](docs/assets/screenshots/03-notificacoes.jpg)

## Stack

| Camada | Tecnologias |
|---|---|
| Backend | Java 21, Spring Boot 4.2, Spring Security (JWT), Spring Data JPA, Flyway, PostgreSQL, springdoc-openapi |
| Frontend | React 19, TypeScript, Vite 8, React Router, TanStack Query, Vitest |
| Qualidade | Testes de integração contra PostgreSQL real, testes unitários, GitHub Actions |

Não usa Docker (decisão D09): o PostgreSQL é instalado localmente.

## Pré-requisitos

- **JDK 21**
- **PostgreSQL 17** (qualquer 16 ou 17 deve servir)
- **Node.js 22.12 ou superior** (exigido pelo Vite 8)
- **Git**

## Instalação

### 1. Clonar o repositório

```bash
git clone https://github.com/r00mul00/korvia.git
cd korvia
```

### 2. Criar o usuário e os bancos no PostgreSQL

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

Edite o `.env` (ele não vai para o Git):

- `KORVIA_DB_URL` e `KORVIA_TEST_DB_URL`: ajuste a **porta** para a do seu PostgreSQL. O exemplo usa `5434`; a instalação padrão usa `5432`.
- `KORVIA_DB_PASSWORD`: a senha do passo 2.
- `KORVIA_JWT_SECRET`: uma chave aleatória com pelo menos 32 caracteres. Gere com `openssl rand -base64 48` ou, no PowerShell, `[Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Maximum 256 }))`.

A aplicação não sobe se o segredo estiver ausente, for curto ou ainda tiver o texto de exemplo (decisão D27).

### 4. Subir o backend

```bash
cd backend
./mvnw spring-boot:run        # Windows: .\mvnw.cmd spring-boot:run
```

Na primeira execução, o Flyway cria todas as tabelas. A API responde em `http://localhost:8080`. A saúde pode ser conferida em `http://localhost:8080/actuator/health`.

### 5. Subir o frontend

Em outro terminal:

```bash
cd frontend
npm install
npm run dev
```

Acesse **http://localhost:5173**. O Vite encaminha `/api` ao backend, então não há configuração de CORS para o uso local.

### 6. Documentação da API

Com o backend no ar, a documentação interativa fica em **http://localhost:8080/swagger-ui.html**.

## Testes

```bash
# Backend: 141 testes (integração contra o banco korvia_test, e unitários)
cd backend
./mvnw test                    # Windows: .\mvnw.cmd test

# Frontend: verificação de tipos e testes
cd frontend
npm run typecheck
npm test
npm run build
```

O CI (`.github/workflows/ci.yml`) roda os mesmos comandos a cada push e pull request, com PostgreSQL 17 como serviço.

## Primeiro administrador

O cadastro cria contas comuns. Para promover uma conta a administrador, use SQL, com o e-mail cadastrado:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'seu@email.com';
```

Não há tela para isso. Está registrado como limitação em [docs/SEGURANCA.md](docs/SEGURANCA.md).

## Estrutura do repositório

```
korvia/
├── backend/        # API REST (monólito modular por pacote: auth, project, task, comment,
│                   #  notification, audit, dashboard, web)
├── frontend/       # Aplicação React + TypeScript
├── docs/           # Decisões técnicas (DECISOES.md) e segurança (SEGURANCA.md)
├── .github/        # Pipeline de integração contínua
├── .env.example    # Modelo de variáveis de ambiente, sem valores reais
└── README.md
```

## Segurança

Resumo do modelo de autenticação, das proteções e das limitações conhecidas: [docs/SEGURANCA.md](docs/SEGURANCA.md).

## Licença

A definir.
