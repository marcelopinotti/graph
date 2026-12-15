package com.marcelo.order.domain;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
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
    @Column(nullable = false, columnDefinition = "jsonb")
    private String payload;


    @Column(name = "criada_em", nullable = false)
    private OffsetDateTime criadaEm;


    // W3C traceparent do span que gravou o evento: o relay manda no header e o consumidor continua o mesmo trace.
    @Column(length = 55)
    private String traceparent;

    @Column(name = "publicada_em")
    private OffsetDateTime publicadaEm;


    protected Outbox() {
    }

    public Outbox(UUID aggregateId, String topico, String payload) {
        this.id = UUID.randomUUID();
        this.aggregateId = aggregateId;
        this.topico = topico;
        this.payload = payload;
        this.criadaEm = OffsetDateTime.now();
        this.traceparent = traceparentAtual();
    }


    public void marcarPublicada() {
        this.publicadaEm = OffsetDateTime.now();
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

    public OffsetDateTime getCriadaEm() {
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
