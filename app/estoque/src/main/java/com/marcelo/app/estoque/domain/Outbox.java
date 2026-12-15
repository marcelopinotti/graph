package com.marcelo.app.estoque.domain;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "outbox")
public class Outbox {

    @Id
    private UUID id;

    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    @Column(nullable = false, length = 100)
    private String topico;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "json")
    private String payload;

    @Column(name = "criada_em", nullable = false)
    private LocalDateTime criadaEm;

    // W3C traceparent do span que gravou o evento: o relay manda no header e o consumidor continua o mesmo trace.
    @Column(length = 55)
    private String traceparent;

    @Column(name = "publicada_em")
    private LocalDateTime publicadaEm;

    protected Outbox() {
    }

    public Outbox(UUID aggregateId, String topico, String payload) {
        this.id = UUID.randomUUID();
        this.aggregateId = aggregateId;
        this.topico = topico;
        this.payload = payload;
        this.criadaEm = LocalDateTime.now();
        this.traceparent = traceparentAtual();
    }

    public void marcarPublicada() {
        this.publicadaEm = LocalDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getAggregateId() {
        return aggregateId;
    }

    public String getTopico() {
        return topico;
    }

    public String getPayload() {
        return payload;
    }

    public LocalDateTime getCriadaEm() {
        return criadaEm;
    }

    public String getTraceparent() {
        return traceparent;
    }

    private static String traceparentAtual() {
        SpanContext ctx = Span.current().getSpanContext();
        return ctx.isValid() ? "00-" + ctx.getTraceId() + "-" + ctx.getSpanId() + "-" + ctx.getTraceFlags().asHex() : null;
    }
}
