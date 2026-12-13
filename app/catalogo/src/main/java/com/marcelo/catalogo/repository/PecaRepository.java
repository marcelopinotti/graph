package com.marcelo.catalogo.repository;

import com.marcelo.catalogo.domain.Peca;
import org.springframework.data.neo4j.repository.Neo4jRepository;

public interface PecaRepository extends Neo4jRepository<Peca, String> {
}
