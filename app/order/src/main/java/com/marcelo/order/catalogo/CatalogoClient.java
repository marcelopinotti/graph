package com.marcelo.order.catalogo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.graphql.client.HttpSyncGraphQlClient;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;


@Component
public class CatalogoClient {


    private static final Logger log = LoggerFactory.getLogger(CatalogoClient.class);

    private final HttpSyncGraphQlClient graphQl;


    CatalogoClient(RestClient.Builder builder, @Value("${catalogo.graphql.url}") String url) {
        this.graphQl = HttpSyncGraphQlClient.create(builder.baseUrl(url).build());
    }
    public Optional<PecaDto> getPeca(String codigo) {
        log.debug(">>> order -> catalogo: consultando peça {}", codigo);
        Optional<PecaDto> peca = Optional.ofNullable(
                graphQl.document("""
                                query($codigo: ID!) {
                                    peca(codigo: $codigo) {
                                        codigo
                                        nome
                                        equivalentes { codigo nome }
                                    }
                                }
                                """)
                        .variable("codigo", codigo)
                        .retrieveSync("peca")
                        .toEntity(PecaDto.class));
        log.debug("<<< catalogo -> order: peça {} {}", codigo, peca.isPresent() ? "encontrada" : "NÃO encontrada");
        return peca;
    }


}
