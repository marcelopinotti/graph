ALTER TABLE ordem
    DROP CONSTRAINT ck_ordem_status;

UPDATE ordem
SET status = 'PENDING'
WHERE status = 'CRIADA';

ALTER TABLE ordem
    ADD CONSTRAINT ck_ordem_status
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'));
