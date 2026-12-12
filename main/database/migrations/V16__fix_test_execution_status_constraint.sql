ALTER TABLE test_executions
    DROP CONSTRAINT IF EXISTS test_executions_result_check;

ALTER TABLE test_executions
    ADD CONSTRAINT test_executions_status_check
    CHECK (status IN ('PASS', 'FAIL', 'BLOCKED'));