-- Seed NetCo (batch CSV internet biller + tiered fee config US-16 AC-3) and initial VELOCITY fraud rule (US-19).
-- Safe and repeatable: inserts only if the fixed ids / codes do not already exist.

IF NOT EXISTS (SELECT 1 FROM dbo.BILLERS WHERE code = 'NETCO')
BEGIN
    INSERT INTO dbo.BILLERS (id, code, name, protocol, active, category)
    VALUES ('b1000000-0000-0000-0000-000000000004', 'NETCO', N'NetCo',
            'BATCH_CSV', 1, 'INTERNET');
    INSERT INTO dbo.BILLER_SERVICES
        (id, biller_id, name, min_amount, max_amount, active, amount_source)
    VALUES ('b2000000-0000-0000-0000-000000000004', 'b1000000-0000-0000-0000-000000000004',
            N'Internet bill', 5.00, 10000.00, 1, 'CUSTOMER');
    INSERT INTO dbo.REQUIRED_INPUT_FIELDS
        (id, biller_service_id, name, validation_pattern, label, field_type)
    VALUES ('b3000000-0000-0000-0000-000000000004', 'b2000000-0000-0000-0000-000000000004',
            'subscriber_id', N'^[0-9]{6,12}$', N'Subscriber ID', 'NUMBER');
END;
GO

IF EXISTS (
    SELECT 1 FROM dbo.BILLER_SERVICES WHERE id = 'b2000000-0000-0000-0000-000000000004'
)
AND NOT EXISTS (
    SELECT 1 FROM dbo.FEE_CONFIGS WHERE biller_service_id = 'b2000000-0000-0000-0000-000000000004'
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
        'f1000000-0000-0000-0000-000000000004',
        'b2000000-0000-0000-0000-000000000004',
        'TIERED',
        NULL,
        NULL,
        NULL,
        200.00,
        2.00,
        4.00,
        1
    );
END;
GO

IF NOT EXISTS (SELECT 1 FROM dbo.FRAUD_RULES WHERE rule_code = 'VELOCITY')
BEGIN
    INSERT INTO dbo.FRAUD_RULES (
        id,
        rule_code,
        rule_type,
        priority,
        configuration_json,
        active
    )
    VALUES (
        'a1000000-0000-0000-0000-000000000001',
        'VELOCITY',
        'VELOCITY',
        1,
        N'{"maxPayments":5,"windowSeconds":60,"blockMinutes":10}',
        1
    );
END;
GO
