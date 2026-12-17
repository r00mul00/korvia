# Korvia

<p align="center">
  <img src="docs/assets/korvia-logo.svg" alt="Símbolo da Korvia: um corvo" width="96" />
</p>

**Korvia** é uma plataforma web para gerenciamento de projetos, equipes e tarefas, com quadro Kanban, comentários, notificações, auditoria e dashboard gerencial.

> Projeto de portfólio em desenvolvimento. Este README será completado na Etapa 11 (entrega).

## Status

Acompanhamento detalhado em [ACOMPANHAMENTO.md](ACOMPANHAMENTO.md).

## Stack (planejada)

| Camada | Tecnologias |
|---|---|
| Backend | Java 21, Spring Boot 4.2.x, Spring Security, Spring Data JPA, Flyway, PostgreSQL, Springdoc OpenAPI |
| Frontend | React 19, TypeScript, Vite 8, React Router, TanStack Query, React Hook Form, Zod |
| Infraestrutura | GitHub Actions, `.env` para configuração. PostgreSQL local (sem Docker, decisão D09) |

As decisões técnicas e suas justificativas estão em [docs/DECISOES.md](docs/DECISOES.md).

## Estrutura do repositório (monorepo)

```
korvia/
├── backend/      # API REST em Spring Boot (monólito modular)
├── frontend/     # Aplicação React + TypeScript
├── docs/         # Decisões técnicas, identidade visual e documentação
├── .env.example  # Modelo de variáveis de ambiente (sem valores reais)
└── README.md
```

## Pré-requisitos (previstos)

- JDK 21
- PostgreSQL 17 (instância local; ver ACOMPANHAMENTO.md, seção 5, para a configuração usada no desenvolvimento)
- Node.js 22.12+ (exigido pelo Vite 8)

## Instalação e execução

Ainda não disponível. As instruções serão adicionadas ao concluir a Etapa 1 (backend) e a Etapa 11 (entrega completa).

## Licença

A definir.
