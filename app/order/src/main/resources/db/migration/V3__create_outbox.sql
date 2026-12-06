-- AULA — Tabela outbox (padrão Transactional Outbox)
-- O evento é gravado AQUI, na mesma transação da ordem, em vez de ir direto para o Kafka.
-- Depois o OutboxRelay (um job que roda a cada 1 s) lê as linhas pendentes e publica no Kafka.
-- Por que V3? O Flyway roda as migrations em ordem pelo número (V1, V2, V3...) e guarda na tabela
-- flyway_schema_history quais já rodaram. Migration que já rodou NUNCA se edita: cria-se uma nova.
CREATE TABLE outbox
(
    id           UUID PRIMARY KEY,
    aggregate_id UUID         NOT NULL, -- id da ordem; vira a chave da mensagem no Kafka
    topico       VARCHAR(100) NOT NULL,
    payload      JSONB        NOT NULL,
    criada_em    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    publicada_em TIMESTAMPTZ            -- null = ainda não foi para o Kafka
);

-- Índice PARCIAL: só inclui as linhas com publicada_em IS NULL (as pendentes).
-- Com o tempo a tabela acumula milhões de linhas já publicadas, mas o índice continua pequeno,
-- porque cada linha sai dele assim que é publicada. A consulta do relay usa exatamente este filtro.
CREATE INDEX idx_outbox_pendentes ON outbox (criada_em) WHERE publicada_em IS NULL;
