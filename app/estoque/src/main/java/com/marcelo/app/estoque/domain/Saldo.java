package com.marcelo.app.estoque.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "saldo")
public class Saldo {

    @Id
    @Column(name = "codigo_peca", length = 50)
    private String codigoPeca;

    @Column(nullable = false)
    private Integer quantidade;

    @Version
    @Column(nullable = false)
    private Long versao;

    protected Saldo() {
    }

    public Saldo(String codigoPeca, Integer quantidade) {
        this.codigoPeca = codigoPeca;
        this.quantidade = quantidade;
    }

    public String getCodigoPeca() {
        return codigoPeca;
    }

    public void setCodigoPeca(String codigoPeca) {
        this.codigoPeca = codigoPeca;
    }

    public Integer getQuantidade() {
        return quantidade;
    }

    public void setQuantidade(Integer quantidade) {
        this.quantidade = quantidade;
    }

    public Long getVersao() {
        return versao;
    }
}
