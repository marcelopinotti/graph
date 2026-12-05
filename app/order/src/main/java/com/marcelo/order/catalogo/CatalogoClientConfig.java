package com.marcelo.order.catalogo;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.graphql.client.HttpSyncGraphQlClient;
import org.springframework.web.client.RestClient;

@Configuration
public class CatalogoClientConfig {

    @Bean
    public HttpSyncGraphQlClient catalogoGraphQl(RestClient.Builder builder, @Value("${catalogo.graphql.url}") String url) {
        return HttpSyncGraphQlClient.create(builder
                .baseUrl(url)
                .build());
    }
}
