package com.marcelo.order;

import com.marcelo.order.catalogo.CatalogoClient;
import com.marcelo.order.catalogo.PecaDto;
import com.marcelo.order.domain.ItemOrder;
import com.marcelo.order.domain.Order;
import com.marcelo.order.domain.StatusOrder;
import com.marcelo.order.kafka.OrderPublisher;
import com.marcelo.order.kafka.RespostaReserva;
import com.marcelo.order.repository.OrderRepository;
import com.marcelo.order.service.OrderService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Passo 7: recusa por falta de saldo -> troca pela equivalente (uma vez por item) ou rejeita
class ReservaRecusadaTest {

    OrderRepository repository = mock(OrderRepository.class);
    CatalogoClient catalogo = mock(CatalogoClient.class);
    OrderPublisher publisher = mock(OrderPublisher.class);
    OrderService service = new OrderService(repository, catalogo, publisher);

    Order ordem = new Order();
    ItemOrder item = new ItemOrder();

    ReservaRecusadaTest() {
        ordem.setId(UUID.randomUUID());
        ordem.setStatus(StatusOrder.PENDING);
        item.setCodigoPeca("P-001");
        item.setQuantidade(2);
        ordem.addItem(item);
        when(repository.findById(ordem.getId())).thenReturn(Optional.of(ordem));
    }

    RespostaReserva recusa(String codigo) {
        return new RespostaReserva(ordem.getId(), UUID.randomUUID(), List.of(), "Sem saldo de " + codigo + ".", codigo);
    }

    void catalogo(String codigo, String... equivalentes) {
        var eq = java.util.Arrays.stream(equivalentes).map(c -> new PecaDto(c, c, List.of())).toList();
        when(catalogo.getPeca(codigo)).thenReturn(Optional.of(new PecaDto(codigo, codigo, eq)));
    }

    @Test
    void trocaPelaEquivalenteEPedeDeNovo() {
        catalogo("P-001", "P-002");

        service.reservaRecusada(recusa("P-001"));

        assertThat(item.getCodigoPeca()).isEqualTo("P-002");
        assertThat(item.getCodigoOriginal()).isEqualTo("P-001");
        assertThat(ordem.getStatus()).isEqualTo(StatusOrder.PENDING);
        verify(publisher).reservaSolicitada(ordem);
    }

    @Test
    void rejeitaQuandoAEquivalenteTambemFalta() {
        item.setCodigoOriginal("P-001");
        item.setCodigoPeca("P-002");

        service.reservaRecusada(recusa("P-002"));

        assertThat(ordem.getStatus()).isEqualTo(StatusOrder.REJECTED);
        assertThat(ordem.getMotivoRejeicao()).contains("P-002");
        verify(publisher, never()).reservaSolicitada(any());
    }

    @Test
    void rejeitaQuandoNaoHaEquivalente() {
        catalogo("P-001");

        service.reservaRecusada(recusa("P-001"));

        assertThat(ordem.getStatus()).isEqualTo(StatusOrder.REJECTED);
        verify(publisher, never()).reservaSolicitada(any());
    }

    @Test
    void ignoraRecusaDuplicadaDePecaJaTrocada() {
        catalogo("P-001", "P-002");
        service.reservaRecusada(recusa("P-001"));

        service.reservaRecusada(recusa("P-001")); // mesma mensagem de novo

        assertThat(item.getCodigoPeca()).isEqualTo("P-002");
        assertThat(ordem.getStatus()).isEqualTo(StatusOrder.PENDING);
        verify(publisher, times(1)).reservaSolicitada(ordem);
    }
}
