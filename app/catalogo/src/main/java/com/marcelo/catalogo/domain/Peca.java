package com.marcelo.catalogo.domain;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;
import org.springframework.data.annotation.Version;

import java.util.ArrayList;
import java.util.List;

@Node("Peca")
public class Peca {

    @Id
    private String codigo;

    @Version
    private Long version;

    private String nome;

    private String fabricante;

    @Relationship(type = "EQUIVALENTE")
    private List<Peca> equivalentes = new ArrayList<>();

    public Peca() {
    }

    public Peca(String codigo, String nome, String fabricante) {
        this.codigo = codigo;
        this.nome = nome;
        this.fabricante = fabricante;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getFabricante() {
        return fabricante;
    }

    public void setFabricante(String fabricante) {
        this.fabricante = fabricante;
    }

    public List<Peca> getEquivalentes() {
        return equivalentes;
    }

    public void setEquivalentes(List<Peca> equivalentes) {
        this.equivalentes = equivalentes;
    }

    public void addEquivalente(Peca equivalente) {
        if (equivalentes.stream().noneMatch(peca -> peca.getCodigo().equals(equivalente.getCodigo()))) {
            equivalentes.add(equivalente);
        }
    }
}
