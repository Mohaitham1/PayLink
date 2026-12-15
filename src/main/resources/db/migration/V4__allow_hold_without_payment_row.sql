-- Allow holds to be created before the PAYMENTS row exists.
-- Person 3 owns PAYMENTS; Hard Case 4 / internal hold APIs must not fail on FK.
IF EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_HOLDS_PAYMENTS' AND parent_object_id = OBJECT_ID('dbo.HOLDS'))
BEGIN
    ALTER TABLE dbo.HOLDS DROP CONSTRAINT FK_HOLDS_PAYMENTS;
END;
