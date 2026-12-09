-- Preenchido quando a peça pedida foi trocada por uma equivalente (uma troca por item).
ALTER TABLE item_ordem
    ADD COLUMN codigo_original VARCHAR(50);
