package com.marcelo.app.estoque.kafka;


import com.marcelo.app.estoque.dtos.EventoPedido;
import com.marcelo.app.estoque.service.ReservaService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class KafkaConsumer {

    private final JsonMapper jsonMapper;
    private final ReservaService reservaService;

    public KafkaConsumer(JsonMapper jsonMapper, ReservaService reservaService) {
        this.jsonMapper = jsonMapper;
        this.reservaService = reservaService;
    }
    @KafkaListener(topics = "${kafka.topic.name}")
    public void consume(String message) {
        try {
            EventoPedido evento = jsonMapper.readValue(message, EventoPedido.class);
            reservaService.reservar(evento);
        } catch (Exception e) {
            throw new IllegalArgumentException("Não foi possível processar o evento de pedido", e);
        }
    }

}
