-- Creates the SQL login the application uses (least privilege: owner of the paylink DB only,
-- not sysadmin). Run with sqlcmd, which replaces $(APP_DB_USER) and $(APP_DB_PASSWORD):
--   sqlcmd ... -v APP_DB_USER=paylink_app APP_DB_PASSWORD=... -i 02-create-app-login.sql
-- Safe to run again: it only creates what is missing and re-applies the password.
IF SUSER_ID(N'$(APP_DB_USER)') IS NULL
    CREATE LOGIN [$(APP_DB_USER)] WITH PASSWORD = N'$(APP_DB_PASSWORD)', DEFAULT_DATABASE = paylink;
ELSE
    ALTER LOGIN [$(APP_DB_USER)] WITH PASSWORD = N'$(APP_DB_PASSWORD)';
GO

USE paylink;
GO

IF USER_ID(N'$(APP_DB_USER)') IS NULL
    CREATE USER [$(APP_DB_USER)] FOR LOGIN [$(APP_DB_USER)];
ALTER ROLE db_owner ADD MEMBER [$(APP_DB_USER)];
GO
