package com.marcelo.order.domain;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "ordem")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "equipamento_tag", nullable = false, length = 50)
    private String equipamentoTag;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusOrder status;

    @Column(name = "criada_em", nullable = false)
    private OffsetDateTime criadaEm;

    @Column(name = "motivo_rejeicao", length = 500)
    private String motivoRejeicao;

    @Version
    private long versao;

    @OneToMany(mappedBy = "ordem", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ItemOrder> itens = new ArrayList<>();

    public Order() {
    }

    public void addItem(ItemOrder item) {
        itens.add(item);
        item.setOrdem(this);
    }

    public void removeItem(ItemOrder item) {
        itens.remove(item);
        item.setOrdem(null);
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getEquipamentoTag() {
        return equipamentoTag;
    }

    public void setEquipamentoTag(String equipamentoTag) {
        this.equipamentoTag = equipamentoTag;
    }

    public StatusOrder getStatus() {
        return status;
    }

    public void setStatus(StatusOrder status) {
        this.status = status;
    }

    public OffsetDateTime getCriadaEm() {
        return criadaEm;
    }

    public void setCriadaEm(OffsetDateTime criadaEm) {
        this.criadaEm = criadaEm;
    }

    public String getMotivoRejeicao() {
        return motivoRejeicao;
    }

    public void setMotivoRejeicao(String motivoRejeicao) {
        this.motivoRejeicao = motivoRejeicao;
    }

    public List<ItemOrder> getItens() {
        return itens;
    }

    public void setItens(List<ItemOrder> itens) {
        this.itens = itens;
    }
}

