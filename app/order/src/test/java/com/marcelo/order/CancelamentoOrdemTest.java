package com.marcelo.order;

import com.marcelo.order.catalogo.CatalogoClient;
import com.marcelo.order.domain.Order;
import com.marcelo.order.domain.StatusOrder;
import com.marcelo.order.kafka.OrderPublisher;
import com.marcelo.order.repository.OrderRepository;
import com.marcelo.order.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

// Cancelamento: ordem APPROVED -> CANCELLED + reserva-cancelada na outbox; já encerrada -> 409 sem evento
class CancelamentoOrdemTest {

    OrderRepository repository = mock(OrderRepository.class);
    OrderPublisher publisher = mock(OrderPublisher.class);
    OrderService service = new OrderService(repository, mock(CatalogoClient.class), publisher);

    Order ordem(StatusOrder status) {
        var ordem = new Order();
        ordem.setId(UUID.randomUUID());
        ordem.setStatus(status);
        ordem.setCriadaEm(java.time.OffsetDateTime.now());
        when(repository.findById(ordem.getId())).thenReturn(Optional.of(ordem));
        return ordem;
    }

    @Test
    void cancelaAprovadaEPedeCompensacao() {
        var ordem = ordem(StatusOrder.APPROVED);

        service.cancelar(ordem.getId());

        assertThat(ordem.getStatus()).isEqualTo(StatusOrder.CANCELLED);
        verify(publisher).reservaCancelada(ordem);
    }

    @Test
    void naoCancelaOrdemJaRejeitada() {
        var ordem = ordem(StatusOrder.REJECTED);

        assertThatThrownBy(() -> service.cancelar(ordem.getId())).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(publisher);
    }
}
