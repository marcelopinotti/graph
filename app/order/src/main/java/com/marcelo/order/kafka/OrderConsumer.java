package com.marcelo.order.kafka;

import com.marcelo.order.service.OrderService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class OrderConsumer {

    private final JsonMapper jsonMapper;
    private final OrderService service;

    public OrderConsumer(JsonMapper jsonMapper, OrderService service) {
        this.jsonMapper = jsonMapper;
        this.service = service;
    }

    @KafkaListener(topics = {"pecas-reservadas", "reserva-recusada"})
    public void consume(String message, @Header(KafkaHeaders.RECEIVED_TOPIC) String topico) {
        RespostaReserva resposta = jsonMapper.readValue(message, RespostaReserva.class);
        switch (topico) {
            case "pecas-reservadas" -> service.aprovar(resposta.ordemId());
            case "reserva-recusada" -> service.rejeitar(resposta.ordemId(), resposta.motivo());
            default -> throw new IllegalStateException("Tópico inesperado: " + topico);
        }
    }
}
