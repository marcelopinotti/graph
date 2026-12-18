ALTER TABLE ordem
    DROP CONSTRAINT ck_ordem_status;

ALTER TABLE ordem
    ADD CONSTRAINT ck_ordem_status
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'));
