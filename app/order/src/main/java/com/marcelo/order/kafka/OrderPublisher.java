package com.marcelo.order.kafka;

import com.marcelo.order.domain.Order;
import com.marcelo.order.domain.Outbox;
import com.marcelo.order.repository.OutboxRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;
import tools.jackson.databind.json.JsonMapper;


@Component
public class OrderPublisher {

    private final OutboxRepository outbox;

    private final JsonMapper jsonMapper;


    @Value("${kafka.topic.name}")
    private String topic;

    public OrderPublisher(OutboxRepository outbox, JsonMapper jsonMapper) {
        this.outbox = outbox;
        this.jsonMapper = jsonMapper;
    }

    public void reservaSolicitada(Order order) {

        var itens = order.getItens().stream()
                .map(i -> new Item(i.getCodigoPeca(), i.getQuantidade()))
                .toList();
        var evento = new ReservaSolicitada(UUID.randomUUID(), order.getId(), itens);

        outbox.save(new Outbox(order.getId(), topic, jsonMapper.writeValueAsString(evento)));
    }

    // O estoque devolve o saldo se chegou a reservar (ex.: a resposta chegou depois do timeout).
    public void reservaCancelada(Order order) {
        var evento = new ReservaCancelada(UUID.randomUUID(), order.getId());
        outbox.save(new Outbox(order.getId(), "reserva-cancelada", jsonMapper.writeValueAsString(evento)));
    }
}
