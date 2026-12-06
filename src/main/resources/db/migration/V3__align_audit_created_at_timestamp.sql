
IF EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE name = N'IX_AUDIT_ENTITY'
      AND object_id = OBJECT_ID(N'dbo.AUDIT_LOG_ENTRIES')
)
BEGIN
    DROP INDEX IX_AUDIT_ENTITY ON dbo.AUDIT_LOG_ENTRIES;
END;
GO

DECLARE @constraintName NVARCHAR(128);

SELECT @constraintName = dc.name
FROM sys.default_constraints dc
INNER JOIN sys.columns c
    ON c.object_id = dc.parent_object_id
    AND c.column_id = dc.parent_column_id
WHERE dc.parent_object_id = OBJECT_ID(N'dbo.AUDIT_LOG_ENTRIES')
  AND c.name = N'created_at';

IF @constraintName IS NOT NULL
BEGIN
    DECLARE @sql NVARCHAR(MAX);

    SET @sql =
        N'ALTER TABLE dbo.AUDIT_LOG_ENTRIES DROP CONSTRAINT '
        + QUOTENAME(@constraintName);

    EXEC sp_executesql @sql;
END;
GO

ALTER TABLE dbo.AUDIT_LOG_ENTRIES
ALTER COLUMN created_at DATETIMEOFFSET(7) NOT NULL;
GO

ALTER TABLE dbo.AUDIT_LOG_ENTRIES
ADD CONSTRAINT DF_AUDIT_LOG_ENTRIES_CREATED_AT
DEFAULT SYSDATETIMEOFFSET() FOR created_at;
GO

CREATE INDEX IX_AUDIT_ENTITY
ON dbo.AUDIT_LOG_ENTRIES(entity_type, entity_id, created_at);
GO
