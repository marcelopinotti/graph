-- Optimistic locking: o timeout e a resposta do estoque podem mexer na mesma ordem ao mesmo tempo.
ALTER TABLE ordem
    ADD COLUMN versao BIGINT NOT NULL DEFAULT 0;
