-- V1: linha de base do schema do Korvia.
-- Esta migration não cria tabelas de negócio: elas entram na Etapa 2 (V2 em diante).
-- Existe para provar que o Flyway executa e registra migrations no banco.
-- Nunca altere um arquivo de migration já aplicado; crie uma nova versão.
SELECT 1;
