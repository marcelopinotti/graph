-- Saldo disponível por peça. O código vem do catálogo; aqui só guardamos quanto tem.
CREATE TABLE saldo
(
    codigo_peca VARCHAR(50) PRIMARY KEY,
    quantidade  INT         NOT NULL,
    versao      BIGINT      NOT NULL DEFAULT 0, -- @Version: duas reservas simultâneas não sobrescrevem uma à outra
    CONSTRAINT ck_saldo_quantidade CHECK (quantidade >= 0)
);


-- Uma linha por reserva-solicitada processada, reservada ou recusada.
-- Uma ordem pode ter mais de uma reserva: o passo 7 da saga pede de novo com a peça equivalente.
CREATE TABLE reserva
(
    id        BINARY(16)  PRIMARY KEY,
    ordem_id  BINARY(16)  NOT NULL,
    status    VARCHAR(20) NOT NULL,
    criada_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT ck_reserva_status CHECK (status IN ('RESERVADA', 'RECUSADA'))
);

CREATE INDEX idx_reserva_ordem_id ON reserva (ordem_id);


CREATE TABLE item_reserva
(
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    reserva_id  BINARY(16)  NOT NULL,
    codigo_peca VARCHAR(50) NOT NULL,
    quantidade  INT         NOT NULL,
    CONSTRAINT fk_item_reserva_reserva FOREIGN KEY (reserva_id)
        REFERENCES reserva (id) ON DELETE CASCADE,
    CONSTRAINT ck_item_reserva_quantidade CHECK (quantidade > 0)
);


-- Idempotência: o Kafka entrega "pelo menos uma vez", então o mesmo evento pode chegar duas vezes.
-- Grava o id do evento na mesma transação da reserva; se o INSERT bater na PK, é duplicado e ignora.
CREATE TABLE evento_processado
(
    evento_id     BINARY(16)  PRIMARY KEY,
    processado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);


-- Outbox, igual à do order: a resposta (pecas-reservadas / reserva-recusada) é gravada aqui
-- junto com a reserva, e um relay publica no Kafka.
CREATE TABLE outbox
(
    id           BINARY(16)   PRIMARY KEY,
    aggregate_id BINARY(16)   NOT NULL, -- id da ordem; vira a chave da mensagem no Kafka
    topico       VARCHAR(100) NOT NULL,
    payload      JSON         NOT NULL,
    criada_em    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    publicada_em DATETIME(6)            -- null = ainda não foi para o Kafka
);

-- MySQL não tem índice parcial (WHERE publicada_em IS NULL), então o índice cobre a tabela toda.
-- Os pendentes ficam juntos no início (NULL vem primeiro), que é o que o relay consulta.
CREATE INDEX idx_outbox_pendentes ON outbox (publicada_em, criada_em);
