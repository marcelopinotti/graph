package com.marcelo.order;

import com.marcelo.order.catalogo.CatalogoClient;
import com.marcelo.order.catalogo.PecaDto;
import com.marcelo.order.domain.ItemOrder;
import com.marcelo.order.dtos.OrderRequest;
import com.marcelo.order.repository.OutboxRepository;
import com.marcelo.order.service.OrderService;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.kafka.KafkaContainer;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

// Passo 3: criar ordem -> linha na outbox -> relay publica em reserva-solicitada -> linha marcada
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ReservaSolicitadaTest {

    @MockitoBean
    CatalogoClient catalogoClient;

    @Autowired
    OrderService orderService;

    @Autowired
    OutboxRepository outbox;

    @Autowired
    KafkaContainer kafka;

    @Autowired
    JsonMapper jsonMapper;

    @Test
    void criarOrdemPublicaReservaSolicitada() {
        when(catalogoClient.getPeca(anyString())).thenReturn(Optional.of(new PecaDto("P1", "Rolamento", List.of())));
        ItemOrder item = new ItemOrder();
        item.setCodigoPeca("P1");
        item.setQuantidade(2);

        var ordem = orderService.createOrder(new OrderRequest("BOMBA-01", List.of(item)));

        try (var consumer = new KafkaConsumer<String, String>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "teste",
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"),
                new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of("reserva-solicitada"));
            var registros = consumer.poll(Duration.ofSeconds(20));

            assertThat(registros.count()).isEqualTo(1);
            var registro = registros.iterator().next();
            System.out.println("MENSAGEM: key=" + registro.key() + " value=" + registro.value());
            assertThat(registro.key()).isEqualTo(ordem.id().toString());
            // compara como JSON, não como texto: o JSONB do Postgres reordena chaves e muda espaços
            var json = jsonMapper.readTree(registro.value());
            assertThat(json.get("eventoId")).isNotNull();   // aleatório; o estoque usa para ignorar entrega repetida
            assertThat(json.get("ordemId").asString()).isEqualTo(ordem.id().toString());
            assertThat(json.get("itens")).isEqualTo(jsonMapper.readTree("[{\"codigoPeca\":\"P1\",\"quantidade\":2}]"));
        }
        assertThat(outbox.findPending()).isEmpty();
    }
}
