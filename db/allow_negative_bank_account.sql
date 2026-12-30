-- Only needed for a database whose ACCOUNTS table has the rule "Balance >= 0".
-- Cash deposits are taken from the bank's own account, so that account must be allowed below zero.
-- Customers are still protected.
--
-- The name of the old rule is different in every database. Find it with:
--   SELECT constraint_name, search_condition_vc FROM user_constraints
--   WHERE table_name = 'ACCOUNTS' AND constraint_type = 'C';

ALTER TABLE ACCOUNTS ADD CONSTRAINT CHK_ACCOUNT_BALANCE
    CHECK (BALANCE >= 0 OR ACCOUNTNUMBER = 'BANK-CASH');

ALTER TABLE ACCOUNTS DROP CONSTRAINT SYS_C008602;
