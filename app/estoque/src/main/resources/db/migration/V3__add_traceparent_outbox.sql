ALTER TABLE outbox ADD COLUMN traceparent VARCHAR(55); -- W3C traceparent de quem gravou o evento; o relay manda no header
