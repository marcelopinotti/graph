-- Reserva CANCELADA: saldo devolvido por reserva-cancelada, ou marcador de que a ordem foi cancelada
-- antes de o pedido de reserva chegar (tópicos diferentes não têm ordem garantida entre si).
ALTER TABLE reserva DROP CHECK ck_reserva_status;
ALTER TABLE reserva
    ADD CONSTRAINT ck_reserva_status CHECK (status IN ('RESERVADA', 'RECUSADA', 'CANCELADA'));
