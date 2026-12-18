-- Seed initial fee configurations for the seeded biller services (US-16 / AMB-15).
-- Electricity and water use a fixed 2.50 EGP fee; mobile top-up uses 1.5% with 1.00 EGP minimum.
-- Safe and repeatable: inserts only when the referenced service exists and no config exists yet.

IF EXISTS (
    SELECT 1 FROM dbo.BILLER_SERVICES WHERE id = 'b2000000-0000-0000-0000-000000000001'
)
AND NOT EXISTS (
    SELECT 1 FROM dbo.FEE_CONFIGS WHERE biller_service_id = 'b2000000-0000-0000-0000-000000000001'
)
BEGIN
    INSERT INTO dbo.FEE_CONFIGS (
        id,
        biller_service_id,
        strategy_type,
        fixed_amount,
        percentage_rate,
        minimum_fee,
        threshold_amount,
        lower_tier_fee,
        upper_tier_fee,
        active
    )
    VALUES (
        'f1000000-0000-0000-0000-000000000001',
        'b2000000-0000-0000-0000-000000000001',
        'FIXED',
        2.50,
        NULL,
        NULL,
        NULL,
        NULL,
        NULL,
        1
    );
END;
GO

IF EXISTS (
    SELECT 1 FROM dbo.BILLER_SERVICES WHERE id = 'b2000000-0000-0000-0000-000000000002'
)
AND NOT EXISTS (
    SELECT 1 FROM dbo.FEE_CONFIGS WHERE biller_service_id = 'b2000000-0000-0000-0000-000000000002'
)
BEGIN
    INSERT INTO dbo.FEE_CONFIGS (
        id,
        biller_service_id,
        strategy_type,
        fixed_amount,
        percentage_rate,
        minimum_fee,
        threshold_amount,
        lower_tier_fee,
        upper_tier_fee,
        active
    )
    VALUES (
        'f1000000-0000-0000-0000-000000000002',
        'b2000000-0000-0000-0000-000000000002',
        'FIXED',
        2.50,
        NULL,
        NULL,
        NULL,
        NULL,
        NULL,
        1
    );
END;
GO

IF EXISTS (
    SELECT 1 FROM dbo.BILLER_SERVICES WHERE id = 'b2000000-0000-0000-0000-000000000003'
)
AND NOT EXISTS (
    SELECT 1 FROM dbo.FEE_CONFIGS WHERE biller_service_id = 'b2000000-0000-0000-0000-000000000003'
)
BEGIN
    INSERT INTO dbo.FEE_CONFIGS (
        id,
        biller_service_id,
        strategy_type,
        fixed_amount,
        percentage_rate,
        minimum_fee,
        threshold_amount,
        lower_tier_fee,
        upper_tier_fee,
        active
    )
    VALUES (
        'f1000000-0000-0000-0000-000000000003',
        'b2000000-0000-0000-0000-000000000003',
        'PERCENTAGE',
        NULL,
        1.5000,
        1.00,
        NULL,
        NULL,
        NULL,
        1
    );
END;
GO
