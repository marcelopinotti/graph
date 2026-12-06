package com.marcelo.order.domain;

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

    public OffsetDateTime getPublicadaEm() {
        return publicadaEm;
    }
}
