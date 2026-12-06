/*
 * Creates the application database and a restricted application login.
 * Values are supplied by docker-compose through SQLCMD variables.
 */
IF DB_ID(N'$(DB_NAME)') IS NULL
BEGIN
    EXEC(N'CREATE DATABASE [$(DB_NAME)]');
END;
GO

IF EXISTS (SELECT 1 FROM sys.sql_logins WHERE name = N'$(DB_USERNAME)')
BEGIN
    ALTER LOGIN [$(DB_USERNAME)] WITH PASSWORD = '$(DB_PASSWORD)';
END
ELSE
BEGIN
    CREATE LOGIN [$(DB_USERNAME)] WITH PASSWORD = '$(DB_PASSWORD)', CHECK_POLICY = ON;
END;
GO

USE [$(DB_NAME)];
GO

IF NOT EXISTS (SELECT 1 FROM sys.database_principals WHERE name = N'$(DB_USERNAME)')
BEGIN
    CREATE USER [$(DB_USERNAME)] FOR LOGIN [$(DB_USERNAME)];
END;
GO

IF NOT EXISTS (
    SELECT 1
    FROM sys.database_role_members
    WHERE role_principal_id = DATABASE_PRINCIPAL_ID(N'db_datareader')
      AND member_principal_id = DATABASE_PRINCIPAL_ID(N'$(DB_USERNAME)')
)
BEGIN
    ALTER ROLE db_datareader ADD MEMBER [$(DB_USERNAME)];
END;
GO

IF NOT EXISTS (
    SELECT 1
    FROM sys.database_role_members
    WHERE role_principal_id = DATABASE_PRINCIPAL_ID(N'db_datawriter')
      AND member_principal_id = DATABASE_PRINCIPAL_ID(N'$(DB_USERNAME)')
)
BEGIN
    ALTER ROLE db_datawriter ADD MEMBER [$(DB_USERNAME)];
END;
GO

GRANT CREATE TABLE TO [$(DB_USERNAME)];
GRANT ALTER ON SCHEMA::dbo TO [$(DB_USERNAME)];
GRANT VIEW DEFINITION TO [$(DB_USERNAME)];
GRANT REFERENCES ON SCHEMA::dbo TO [$(DB_USERNAME)];
GO
