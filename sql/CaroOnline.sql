/* ============================================================================
   CaroOnline - Script tao database, bang tai khoan va login cho game Caro Online.
   Chay bang quyen sysadmin (Windows auth):
       sqlcmd -S tcp:localhost,1433 -E -C -i sql\CaroOnline.sql
   ============================================================================ */

IF DB_ID('CaroOnline') IS NULL
    CREATE DATABASE CaroOnline;
GO

USE CaroOnline;
GO

/* Bang tai khoan: ten dang nhap khong phan biet hoa thuong (collation CI),
   mat khau luu dang salt + hash PBKDF2, kem diem Elo / xu / vat pham. */
IF OBJECT_ID('dbo.Accounts', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.Accounts (
        Username     NVARCHAR(16)   COLLATE SQL_Latin1_General_CP1_CI_AS NOT NULL
                       CONSTRAINT PK_Accounts PRIMARY KEY,
        DisplayName  NVARCHAR(40)   NOT NULL,
        Salt         VARCHAR(64)    NOT NULL,
        PasswordHash VARCHAR(128)   NOT NULL,
        Score        INT            NOT NULL CONSTRAINT DF_Accounts_Score  DEFAULT (1000),
        Coins        INT            NOT NULL CONSTRAINT DF_Accounts_Coins  DEFAULT (300),
        Wins         INT            NOT NULL CONSTRAINT DF_Accounts_Wins   DEFAULT (0),
        Losses       INT            NOT NULL CONSTRAINT DF_Accounts_Losses DEFAULT (0),
        Draws        INT            NOT NULL CONSTRAINT DF_Accounts_Draws  DEFAULT (0),
        OwnedItems   NVARCHAR(1000) NOT NULL CONSTRAINT DF_Accounts_Owned  DEFAULT (''),
        XSkin        VARCHAR(40)    NOT NULL CONSTRAINT DF_Accounts_XSkin  DEFAULT ('x_classic'),
        OSkin        VARCHAR(40)    NOT NULL CONSTRAINT DF_Accounts_OSkin  DEFAULT ('o_classic'),
        BoardSkin    VARCHAR(40)    NOT NULL CONSTRAINT DF_Accounts_Board  DEFAULT ('board_wood'),
        CreatedAt    DATETIME2      NOT NULL CONSTRAINT DF_Accounts_Created DEFAULT (SYSUTCDATETIME())
    );

    /* Ho tro truy van bang xep hang nhanh theo diem. */
    CREATE INDEX IX_Accounts_Score ON dbo.Accounts (Score DESC, Wins DESC);
END
GO

/* Login + user cho ung dung dung SQL Authentication (server o Mixed Mode).
   Doi mat khau o day VA trong config/app-config.xml neu muon. */
IF SUSER_ID('caro_app') IS NULL
    CREATE LOGIN caro_app WITH PASSWORD = 'Caro@2026!', CHECK_POLICY = OFF;
GO

USE CaroOnline;
GO

IF USER_ID('caro_app') IS NULL
    CREATE USER caro_app FOR LOGIN caro_app;
GO

ALTER ROLE db_owner ADD MEMBER caro_app;
GO

PRINT 'CaroOnline da san sang.';
GO
