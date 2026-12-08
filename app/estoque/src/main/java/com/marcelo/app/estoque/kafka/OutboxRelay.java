package com.marcelo.app.estoque.kafka;

import com.marcelo.app.estoque.domain.Outbox;
import com.marcelo.app.estoque.repository.OutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;


@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxRepository outbox;

    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxRelay(OutboxRepository outbox, KafkaTemplate<String, String> kafkaTemplate) {
        this.outbox = outbox;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelay = 1000)
    public void publicarPendentes() {

        for (Outbox evento : outbox.findPending()) {
            try {
                kafkaTemplate.send(evento.getTopico(), evento.getAggregateId().toString(), evento.getPayload()).get();
            } catch (Exception e) {

                log.warn("falha ao publicar outbox {}: {}", evento.getId(), e.getMessage());

                if (e instanceof InterruptedException) Thread.currentThread().interrupt();
                return;
            }
            evento.marcarPublicada();
            outbox.save(evento);
        }
    }
}
