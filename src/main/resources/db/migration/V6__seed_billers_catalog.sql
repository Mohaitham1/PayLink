-- Seed the three mock billers (fixed ids so other modules can reference them).
IF NOT EXISTS (SELECT 1 FROM dbo.BILLERS WHERE code = 'ELECTROCO')
BEGIN
    INSERT INTO dbo.BILLERS (id, code, name, protocol, active, category)
    VALUES ('b1000000-0000-0000-0000-000000000001', 'ELECTROCO', N'ElectroCo',
            'REST_JSON', 1, 'ELECTRICITY');
    INSERT INTO dbo.BILLER_SERVICES
        (id, biller_id, name, min_amount, max_amount, active, amount_source)
    VALUES ('b2000000-0000-0000-0000-000000000001', 'b1000000-0000-0000-0000-000000000001',
            N'Electricity bill', 5.00, 10000.00, 1, 'INQUIRY');
    INSERT INTO dbo.REQUIRED_INPUT_FIELDS
        (id, biller_service_id, name, validation_pattern, label, field_type)
    VALUES ('b3000000-0000-0000-0000-000000000001', 'b2000000-0000-0000-0000-000000000001',
            'meter_number', N'^[0-9]{6,12}$', N'Meter number', 'NUMBER');
END;
GO

IF NOT EXISTS (SELECT 1 FROM dbo.BILLERS WHERE code = 'AQUACO')
BEGIN
    INSERT INTO dbo.BILLERS (id, code, name, protocol, active, category)
    VALUES ('b1000000-0000-0000-0000-000000000002', 'AQUACO', N'AquaCo',
            'SOAP_XML', 1, 'WATER');
    INSERT INTO dbo.BILLER_SERVICES
        (id, biller_id, name, min_amount, max_amount, active, amount_source)
    VALUES ('b2000000-0000-0000-0000-000000000002', 'b1000000-0000-0000-0000-000000000002',
            N'Water bill', 5.00, 10000.00, 1, 'INQUIRY');
    INSERT INTO dbo.REQUIRED_INPUT_FIELDS
        (id, biller_service_id, name, validation_pattern, label, field_type)
    VALUES ('b3000000-0000-0000-0000-000000000002', 'b2000000-0000-0000-0000-000000000002',
            'account_number', N'^[0-9]{6,12}$', N'Account number', 'NUMBER');
END;
GO

IF NOT EXISTS (SELECT 1 FROM dbo.BILLERS WHERE code = 'TOPUPNET')
BEGIN
    INSERT INTO dbo.BILLERS (id, code, name, protocol, active, category)
    VALUES ('b1000000-0000-0000-0000-000000000003', 'TOPUPNET', N'TopUpNet',
            'REST_JSON_ASYNC', 1, 'MOBILE');
    INSERT INTO dbo.BILLER_SERVICES
        (id, biller_id, name, min_amount, max_amount, active, amount_source)
    VALUES ('b2000000-0000-0000-0000-000000000003', 'b1000000-0000-0000-0000-000000000003',
            N'Mobile top-up', 5.00, 10000.00, 1, 'CUSTOMER');
    INSERT INTO dbo.REQUIRED_INPUT_FIELDS
        (id, biller_service_id, name, validation_pattern, label, field_type)
    VALUES ('b3000000-0000-0000-0000-000000000003', 'b2000000-0000-0000-0000-000000000003',
            'phone_number', N'^01[0125][0-9]{8}$', N'Phone number', 'NUMBER');
END;
GO