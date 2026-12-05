package com.marcelo.catalogo.controller;

import com.marcelo.catalogo.domain.NovaPecaInput;
import com.marcelo.catalogo.domain.Peca;
import com.marcelo.catalogo.repository.PecaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Controller
public class PecaGraphQlController {

    private static final Logger log = LoggerFactory.getLogger(PecaGraphQlController.class);

    private final PecaRepository repository;

    public PecaGraphQlController(PecaRepository repository) {
        this.repository = repository;
    }

    @QueryMapping
    public Peca peca(@Argument String codigo) {
        log.info("query peca recebida: {}", codigo);
        return repository.findById(codigo).orElse(null);
    }

    @QueryMapping
    public List<Peca> pecas(@Argument List<String> codigos) {
        Map<String, Peca> pecasPorCodigo = new HashMap<>();
        repository.findAllById(codigos).forEach(peca -> pecasPorCodigo.put(peca.getCodigo(), peca));
        return codigos.stream()
                .map(pecasPorCodigo::get)
                .filter(Objects::nonNull)
                .toList();
    }

    @MutationMapping
    public Peca cadastrarPeca(@Argument NovaPecaInput input) {
        // reaproveita a existente (com @Version carregado); new Peca com version null só serve para código novo
        Peca peca = repository.findById(input.codigo()).orElseGet(Peca::new);
        peca.setCodigo(input.codigo());
        peca.setNome(input.nome());
        peca.setFabricante(input.fabricante());
        return repository.save(peca);
    }

    @MutationMapping
    public Peca adicionarEquivalencia(@Argument String codigo, @Argument String equivalente) {
        Peca peca = buscar(codigo);
        peca.addEquivalente(buscar(equivalente));
        return repository.save(peca);
    }

    private Peca buscar(String codigo) {
        return repository.findById(codigo)
                .orElseThrow(() -> new IllegalArgumentException("Peça não encontrada: " + codigo));
    }

}
