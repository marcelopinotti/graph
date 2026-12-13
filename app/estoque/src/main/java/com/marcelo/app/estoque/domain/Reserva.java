package com.marcelo.app.estoque.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "reserva")
public class Reserva {

    @Id
    private UUID id;

    @Column(name = "ordem_id", nullable = false)
    private UUID ordemId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusReserva status;

    @Column(name = "criada_em", nullable = false)
    private LocalDateTime criadaEm;

    @OneToMany(mappedBy = "reserva", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ItemReserva> itens = new ArrayList<>();

    protected Reserva() {
    }

    public Reserva(UUID ordemId, StatusReserva status) {
        this.id = UUID.randomUUID();
        this.ordemId = ordemId;
        this.status = status;
        this.criadaEm = LocalDateTime.now();
    }

    public void addItem(ItemReserva item) {
        itens.add(item);
        item.setReserva(this);
    }

    public void removeItem(ItemReserva item) {
        itens.remove(item);
        item.setReserva(null);
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrdemId() {
        return ordemId;
    }

    public void setOrdemId(UUID ordemId) {
        this.ordemId = ordemId;
    }

    public StatusReserva getStatus() {
        return status;
    }

    public void setStatus(StatusReserva status) {
        this.status = status;
    }

    public LocalDateTime getCriadaEm() {
        return criadaEm;
    }

    public List<ItemReserva> getItens() {
        return itens;
    }
}
