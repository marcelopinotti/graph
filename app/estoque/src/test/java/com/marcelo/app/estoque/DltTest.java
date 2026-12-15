package com.marcelo.app.estoque;

import com.marcelo.app.estoque.dtos.EventoPedido;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ListenerExecutionFailedException;
import org.springframework.kafka.listener.MessageListenerContainer;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// JSON quebrado vai direto para <tópico>-dlt, sem gastar as 3 tentativas
class DltTest {

    @SuppressWarnings("unchecked")
    KafkaTemplate<String, String> template = mock(KafkaTemplate.class);

    @Test
    void jsonInvalidoVaiDiretoParaDlt() {
        when(template.send(any(ProducerRecord.class))).thenReturn(CompletableFuture.completedFuture(null));
        var erro = assertThrows(JacksonException.class, () -> JsonMapper.builder().build().readValue("{quebrado", EventoPedido.class));
        var mensagem = new ConsumerRecord<>("reserva-solicitada", 0, 42L, "ordem-1", "{quebrado");

        boolean tratada = new EstoqueApplication().errorHandler(template)
                .handleOne(new ListenerExecutionFailedException("falhou", erro), mensagem, mock(Consumer.class), mock(MessageListenerContainer.class));

        assertThat(tratada).isTrue();
        verify(template).send(argThat((ProducerRecord<String, String> r) -> r.topic().equals("reserva-solicitada-dlt") && r.value().equals("{quebrado")));
    }
}
