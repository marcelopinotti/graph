package com.marcelo.app.estoque;

import com.marcelo.app.estoque.domain.ItemReserva;
import com.marcelo.app.estoque.domain.Reserva;
import com.marcelo.app.estoque.domain.Saldo;
import com.marcelo.app.estoque.domain.StatusReserva;
import com.marcelo.app.estoque.dtos.EventoPedido;
import com.marcelo.app.estoque.dtos.ItemPedido;
import com.marcelo.app.estoque.dtos.ReservaCancelada;
import com.marcelo.app.estoque.repository.EventoProcessadoRepository;
import com.marcelo.app.estoque.repository.OutboxRepository;
import com.marcelo.app.estoque.repository.ReservaRepository;
import com.marcelo.app.estoque.repository.SaldoRepository;
import com.marcelo.app.estoque.service.ReservaService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

// reserva-cancelada: devolve o saldo uma vez só, e bloqueia a reserva que chegar depois do cancelamento
class CancelamentoTest {

    SaldoRepository saldos = mock(SaldoRepository.class);
    ReservaRepository reservas = mock(ReservaRepository.class);
    EventoProcessadoRepository processados = mock(EventoProcessadoRepository.class);
    OutboxRepository outbox = mock(OutboxRepository.class);
    ReservaService service = new ReservaService(saldos, reservas, processados, outbox, mock(JsonMapper.class));

    UUID ordemId = UUID.randomUUID();
    ReservaCancelada cancelamento = new ReservaCancelada(UUID.randomUUID(), ordemId);

    @Test
    void devolveOSaldoEMarcaCancelada() {
        Saldo nsk = new Saldo("NSK", 3);
        Reserva reserva = new Reserva(ordemId, StatusReserva.RESERVADA);
        reserva.addItem(new ItemReserva("NSK", 2));
        when(reservas.findByOrdemIdAndStatus(ordemId, StatusReserva.RESERVADA)).thenReturn(List.of(reserva));
        when(saldos.findById("NSK")).thenReturn(Optional.of(nsk));

        service.cancelar(cancelamento);

        assertThat(nsk.getQuantidade()).isEqualTo(5);
        assertThat(reserva.getStatus()).isEqualTo(StatusReserva.CANCELADA);
    }

    @Test
    void cancelamentoRepetidoNaoDevolveDeNovo() {
        when(processados.existsById(cancelamento.eventoId())).thenReturn(true);

        service.cancelar(cancelamento);

        verifyNoInteractions(saldos);
        verify(reservas, never()).save(any());
    }

    @Test
    void cancelamentoAntesDaReservaBloqueiaOPedido() {
        service.cancelar(cancelamento);
        verify(reservas).save(argThat(r -> r.getStatus() == StatusReserva.CANCELADA && r.getItens().isEmpty()));

        when(reservas.existsByOrdemIdAndStatus(ordemId, StatusReserva.CANCELADA)).thenReturn(true);
        service.reservar(new EventoPedido(UUID.randomUUID(), ordemId, List.of(new ItemPedido("NSK", 2))));

        verifyNoInteractions(saldos);
        verifyNoInteractions(outbox);
    }
}
