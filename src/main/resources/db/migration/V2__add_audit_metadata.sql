-- Extend the shared audit record to capture the Phase 1 reason and before/after requirements.
ALTER TABLE dbo.AUDIT_LOG_ENTRIES
ADD reason_code VARCHAR(100) NULL,
    details_json NVARCHAR(MAX) NULL;
GO

UPDATE dbo.AUDIT_LOG_ENTRIES
SET reason_code = 'LEGACY'
WHERE reason_code IS NULL;
GO

ALTER TABLE dbo.AUDIT_LOG_ENTRIES
ALTER COLUMN reason_code VARCHAR(100) NOT NULL;
GO

ALTER TABLE dbo.AUDIT_LOG_ENTRIES
ADD CONSTRAINT CK_AUDIT_LOG_DETAILS_JSON
CHECK (details_json IS NULL OR ISJSON(details_json) = 1);
GO

CREATE TRIGGER dbo.TR_AUDIT_LOG_ENTRIES_IMMUTABLE
ON dbo.AUDIT_LOG_ENTRIES
INSTEAD OF UPDATE, DELETE
AS
BEGIN
    SET NOCOUNT ON;
    THROW 51001, 'Audit log entries are immutable.', 1;
END;
GO
