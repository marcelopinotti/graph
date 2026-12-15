package com.marcelo.app.estoque.kafka;


import com.marcelo.app.estoque.dtos.EventoPedido;
import com.marcelo.app.estoque.dtos.ReservaCancelada;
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
    @KafkaListener(topics = "reserva-solicitada")
    public void consume(String message) {
        reservaService.reservar(jsonMapper.readValue(message, EventoPedido.class));
    }

    @KafkaListener(topics = "reserva-cancelada")
    public void cancelar(String message) {
        reservaService.cancelar(jsonMapper.readValue(message, ReservaCancelada.class));
    }

}
