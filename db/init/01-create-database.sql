-- Creates the PayLink database if it does not exist.
-- SQL Server (unlike MySQL/Postgres images) does not create a database from env vars,
-- so this script is run once against a fresh server (e.g. by docker compose in step 2).
-- Tables are NOT created here: Flyway migrations in src/main/resources/db/migration do that.
IF DB_ID(N'paylink') IS NULL
    CREATE DATABASE paylink;
GO
