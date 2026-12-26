-- Demo data, `local` profile only. Every amount is a balanced journal, exactly like real postings.
DECLARE
    v_exists NUMBER;

    PROCEDURE open_account(p_id VARCHAR2, p_number VARCHAR2, p_customer VARCHAR2, p_holder VARCHAR2,
                           p_product VARCHAR2, p_type VARCHAR2) IS
    BEGIN
        INSERT INTO accounts (id, account_number, customer_id, holder_name, product_name, type, status, currency, balance, created_at)
        VALUES (p_id, p_number, p_customer, p_holder, p_product, p_type, 'ACTIVE', 'LKR', 0, SYSTIMESTAMP - INTERVAL '90' DAY);
    END;

    PROCEDURE post(p_ref VARCHAR2, p_account VARCHAR2, p_direction VARCHAR2, p_amount NUMBER,
                   p_description VARCHAR2, p_days_ago NUMBER) IS
        v_journal VARCHAR2(36);
        v_balance NUMBER;
        v_at      TIMESTAMP WITH TIME ZONE := SYSTIMESTAMP - NUMTODSINTERVAL(p_days_ago, 'DAY');
    BEGIN
        v_journal := 'd0000000-0000-4000-8000-' || LPAD(p_ref, 12, '0');
        INSERT INTO journals (id, reference, request_hash, posted_at)
        VALUES (v_journal, 'SEED-' || p_ref, 'seed', v_at);
        UPDATE accounts SET balance = balance + CASE p_direction WHEN 'CREDIT' THEN p_amount ELSE -p_amount END
        WHERE id = p_account RETURNING balance INTO v_balance;
        INSERT INTO ledger_entries (journal_id, account_id, direction, amount, balance_after, description, posted_at)
        VALUES (v_journal, p_account, p_direction, p_amount, v_balance, p_description, v_at);
        INSERT INTO ledger_entries (journal_id, account_id, direction, amount, description, posted_at)
        VALUES (v_journal, 'b0000000-0000-4000-8000-000000000004',
                CASE p_direction WHEN 'CREDIT' THEN 'DEBIT' ELSE 'CREDIT' END, p_amount, p_description, v_at);
    END;
BEGIN
    SELECT COUNT(*) INTO v_exists FROM accounts WHERE customer_id IS NOT NULL;
    IF v_exists > 0 THEN
        RETURN;
    END IF;

    open_account('e0000000-0000-4000-8000-000000000001', '100010001001', 'c0000000-0000-4000-8000-000000000001', 'N. D. PERERA', 'Everyday Savings', 'SAVINGS');
    open_account('e0000000-0000-4000-8000-000000000002', '100010001002', 'c0000000-0000-4000-8000-000000000001', 'N. D. PERERA', 'Current Account', 'CURRENT');
    open_account('e0000000-0000-4000-8000-000000000003', '100020002001', 'c0000000-0000-4000-8000-000000000002', 'K. D. SELVAM', 'Everyday Savings', 'SAVINGS');

    post('1', 'e0000000-0000-4000-8000-000000000001', 'CREDIT', 185000, 'Opening deposit', 62);
    post('2', 'e0000000-0000-4000-8000-000000000002', 'CREDIT', 60000, 'Opening deposit', 62);
    post('3', 'e0000000-0000-4000-8000-000000000003', 'CREDIT', 240000, 'Opening deposit', 60);
    post('4', 'e0000000-0000-4000-8000-000000000001', 'CREDIT', 210000, 'Salary October', 57);
    post('5', 'e0000000-0000-4000-8000-000000000001', 'DEBIT', 18450.75, 'Card purchase, supermarket', 51);
    post('6', 'e0000000-0000-4000-8000-000000000001', 'DEBIT', 65000, 'House rent', 48);
    post('7', 'e0000000-0000-4000-8000-000000000002', 'DEBIT', 7200, 'Card purchase, fuel', 41);
    post('8', 'e0000000-0000-4000-8000-000000000001', 'DEBIT', 20000, 'ATM withdrawal', 35);
    post('9', 'e0000000-0000-4000-8000-000000000001', 'CREDIT', 210000, 'Salary November', 27);
    post('10', 'e0000000-0000-4000-8000-000000000001', 'DEBIT', 65000, 'House rent', 18);
    post('11', 'e0000000-0000-4000-8000-000000000003', 'DEBIT', 12380.50, 'Card purchase, pharmacy', 12);
    post('12', 'e0000000-0000-4000-8000-000000000001', 'DEBIT', 22915.20, 'Card purchase, supermarket', 6);
    post('13', 'e0000000-0000-4000-8000-000000000001', 'CREDIT', 1284.35, 'Savings interest', 2);
END;
/
