-- Пользователь и база для QA-сервиса в локальном PostgreSQL.
-- Выполнить под суперпользователем:
--   psql -U postgres -f scripts/create-db.sql
-- Таблицы создавать не нужно: сервис сам создаёт их при старте (src/main/resources/db/schema.sql).

CREATE USER qa WITH PASSWORD 'qa';
CREATE DATABASE qa_service OWNER qa;
