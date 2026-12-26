-- Demo data, `local` profile only. Billers are invented.
MERGE INTO billers b USING (
    SELECT * FROM (VALUES
        ('ELEC', 'Island Electricity', 'Electricity', 'Account number', '[0-9]{10}'),
        ('WATER', 'Island Water', 'Water', 'Account number', '[0-9]{10}'),
        ('TELCO', 'Lagoon Mobile', 'Mobile', 'Phone number', '07[0-9]{8}'),
        ('FIBRE', 'Lagoon Fibre', 'Internet', 'Customer ID', 'LF[0-9]{6}')
    ) v (code, name, category, reference_label, reference_pattern)
) s ON (b.code = s.code)
WHEN NOT MATCHED THEN INSERT (code, name, category, reference_label, reference_pattern)
    VALUES (s.code, s.name, s.category, s.reference_label, s.reference_pattern);

MERGE INTO payees p USING (
    SELECT * FROM (VALUES
        ('f0000000-0000-4000-8000-000000000001', 'c0000000-0000-4000-8000-000000000001', 'Kavitha', '9001', '100020002001', 'K. D. SELVAM'),
        ('f0000000-0000-4000-8000-000000000002', 'c0000000-0000-4000-8000-000000000001', 'Landlord', '7278', '104200001234', 'S. DEMO FERNANDO')
    ) v (id, customer_id, nickname, bank_code, account_number, account_name)
) s ON (p.id = s.id)
WHEN NOT MATCHED THEN INSERT (id, customer_id, nickname, bank_code, account_number, account_name, created_at)
    VALUES (s.id, s.customer_id, s.nickname, s.bank_code, s.account_number, s.account_name, SYSTIMESTAMP);
