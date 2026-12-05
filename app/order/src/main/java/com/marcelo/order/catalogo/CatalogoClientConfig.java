package com.marcelo.order.catalogo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.graphql.client.HttpSyncGraphQlClient;

@Configuration
public class CatalogoClientConfig {

    @Value("${catalogo.graphql.url}")
    private String graphqlUrl;


    @Bean
    public HttpSyncGraphQlClient catalogoGraphQlClient() {
         return HttpSyncGraphQlClient.builder()
                .url(graphqlUrl)
                .build();

    }
}
