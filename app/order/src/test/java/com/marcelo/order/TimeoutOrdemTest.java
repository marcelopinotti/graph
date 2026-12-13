package com.marcelo.order;

import com.marcelo.order.catalogo.CatalogoClient;
import com.marcelo.order.domain.Order;
import com.marcelo.order.domain.StatusOrder;
import com.marcelo.order.kafka.OrderPublisher;
import com.marcelo.order.repository.OrderRepository;
import com.marcelo.order.service.OrderService;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

// Timeout: ordem PENDING vencida -> REJECTED com motivo + reserva-cancelada na outbox
class TimeoutOrdemTest {

    OrderRepository repository = mock(OrderRepository.class);
    OrderPublisher publisher = mock(OrderPublisher.class);
    OrderService service = new OrderService(repository, mock(CatalogoClient.class), publisher);

    @Test
    void rejeitaECancelaOrdemVencida() {
        var agora = OffsetDateTime.now();
        var ordem = new Order();
        ordem.setId(UUID.randomUUID());
        ordem.setStatus(StatusOrder.PENDING);
        when(repository.findByStatusAndCriadaEmBefore(StatusOrder.PENDING, agora.minusMinutes(5))).thenReturn(List.of(ordem));

        service.expirarPendentes(agora);

        assertThat(ordem.getStatus()).isEqualTo(StatusOrder.REJECTED);
        assertThat(ordem.getMotivoRejeicao()).contains("5 min");
        verify(publisher).reservaCancelada(ordem);
    }
}
