package com.marcelo.app.estoque.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "evento_processado")
public class EventoProcessado {

    @Id
    @Column(name = "evento_id")
    private UUID eventoId;

    @Column(name = "processado_em", nullable = false)
    private LocalDateTime processadoEm;

    protected EventoProcessado() {
    }

    public EventoProcessado(UUID eventoId) {
        this.eventoId = eventoId;
        this.processadoEm = LocalDateTime.now();
    }

    public UUID getEventoId() {
        return eventoId;
    }

    public LocalDateTime getProcessadoEm() {
        return processadoEm;
    }
}
