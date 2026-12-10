-- Update default BANK fund display name to OCB Bank
UPDATE funds
SET name = 'Ngân hàng OCB',
    updated_at = NOW()
WHERE code = 'BANK';
