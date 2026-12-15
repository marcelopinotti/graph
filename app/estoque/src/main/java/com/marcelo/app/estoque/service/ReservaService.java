package com.marcelo.app.estoque.service;

import com.marcelo.app.estoque.domain.EventoProcessado;
import com.marcelo.app.estoque.domain.ItemReserva;
import com.marcelo.app.estoque.domain.Outbox;
import com.marcelo.app.estoque.domain.Reserva;
import com.marcelo.app.estoque.domain.Saldo;
import com.marcelo.app.estoque.domain.StatusReserva;
import com.marcelo.app.estoque.dtos.*;
import com.marcelo.app.estoque.repository.EventoProcessadoRepository;
import com.marcelo.app.estoque.repository.OutboxRepository;
import com.marcelo.app.estoque.repository.ReservaRepository;
import com.marcelo.app.estoque.repository.SaldoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ReservaService {

    static final String TOPICO_RESERVADAS = "pecas-reservadas";
    static final String TOPICO_RECUSADA = "reserva-recusada";

    private final SaldoRepository saldos;
    private final ReservaRepository reservas;
    private final EventoProcessadoRepository eventosProcessados;
    private final OutboxRepository outbox;
    private final JsonMapper jsonMapper;

    public ReservaService(SaldoRepository saldos, ReservaRepository reservas,
                          EventoProcessadoRepository eventosProcessados, OutboxRepository outbox,
                          JsonMapper jsonMapper) {
        this.saldos = saldos;
        this.reservas = reservas;
        this.eventosProcessados = eventosProcessados;
        this.outbox = outbox;
        this.jsonMapper = jsonMapper;
    }

    @Transactional
    public void reservar(EventoPedido evento) {
        validar(evento);

        if (jaProcessado(evento.eventoId())) {
            return;
        }
        if (reservas.existsByOrdemIdAndStatus(evento.ordemId(), StatusReserva.CANCELADA)) {
            return;
        }

        // A mesma peça pode vir em mais de uma linha: soma antes de comparar com o saldo.
        Map<String, Integer> pedido = evento.itens().stream()
                .collect(Collectors.toMap(ItemPedido::codigoPeca, ItemPedido::quantidade, Integer::sum, LinkedHashMap::new));

        Map<String, Saldo> saldoPorPeca = saldos.findAllById(pedido.keySet())
                .stream()
                .collect(Collectors.toMap(Saldo::getCodigoPeca, Function.identity()));

        Recusa recusa = recusa(pedido, saldoPorPeca);
        StatusReserva status = recusa == null ? StatusReserva.RESERVADA : StatusReserva.RECUSADA;

        Reserva reserva = new Reserva(evento.ordemId(), status);
        pedido.forEach((codigo, quantidade) -> reserva.addItem(new ItemReserva(codigo, quantidade)));

        if (status == StatusReserva.RESERVADA) {
            pedido.forEach((codigo, quantidade) -> {
                Saldo saldo = saldoPorPeca.get(codigo);
                saldo.setQuantidade(saldo.getQuantidade() - quantidade);
            });
        }
        reservas.save(reserva);

        List<ItemPedido> itens = pedido.entrySet().stream()
                .map(e -> new ItemPedido(e.getKey(), e.getValue()))
                .toList();
        var resposta = recusa == null
                ? new RespostaReserva(evento.ordemId(), reserva.getId(), itens, null, null)
                : new RespostaReserva(evento.ordemId(), reserva.getId(), itens, recusa.motivo(), recusa.codigoPeca());
        String topico = (status == StatusReserva.RESERVADA) ? TOPICO_RESERVADAS : TOPICO_RECUSADA;
        outbox.save(new Outbox(evento.ordemId(), topico, jsonMapper.writeValueAsString(resposta)));
    }

    /**
     * Compensação: devolve o saldo das reservas RESERVADA da ordem e as marca CANCELADA.
     * Sem reserva ainda, grava uma CANCELADA vazia para o reservar() recusar o pedido que chegar depois.
     */
    @Transactional
    public void cancelar(ReservaCancelada evento) {
        if (evento == null || evento.eventoId() == null || evento.ordemId() == null) {
            throw new IllegalArgumentException("Evento sem eventoId ou ordemId.");
        }
        if (jaProcessado(evento.eventoId())) {
            return;
        }

        List<Reserva> reservadas = reservas.findByOrdemIdAndStatus(evento.ordemId(), StatusReserva.RESERVADA);
        if (reservadas.isEmpty()) {
            if (!reservas.existsByOrdemIdAndStatus(evento.ordemId(), StatusReserva.CANCELADA)) {
                reservas.save(new Reserva(evento.ordemId(), StatusReserva.CANCELADA));
            }
            return;
        }
        for (Reserva reserva : reservadas) {
            for (ItemReserva item : reserva.getItens()) {
                Saldo saldo = saldos.findById(item.getCodigoPeca()).orElseThrow(
                        () -> new IllegalStateException("Saldo de " + item.getCodigoPeca() + " sumiu."));
                saldo.setQuantidade(saldo.getQuantidade() + item.getQuantidade());
            }
            reserva.setStatus(StatusReserva.CANCELADA);
        }
    }

    /** Grava o eventoId; true se ele já tinha sido processado (entrega repetida do Kafka). */
    private boolean jaProcessado(UUID eventoId) {
        if (eventosProcessados.existsById(eventoId)) {
            return true;
        }
        eventosProcessados.save(new EventoProcessado(eventoId));
        return false;
    }


    /** null = dá para reservar tudo. */
    public static Recusa recusa(Map<String, Integer> pedido, Map<String, Saldo> saldoPorPeca) {
        for (var e : pedido.entrySet()) {
            Saldo saldo = saldoPorPeca.get(e.getKey());
            if (saldo == null) {
                return new Recusa(e.getKey(), "Peça " + e.getKey() + " não existe no estoque.");
            }
            if (saldo.getQuantidade() < e.getValue()) {
                return new Recusa(e.getKey(),
                        "Peça " + e.getKey() + ": pedido " + e.getValue() + ", disponível " + saldo.getQuantidade() + ".");
            }
        }
        return null;
    }

    private static void validar(EventoPedido evento) {
        if (evento == null || evento.eventoId() == null || evento.ordemId() == null) {
            throw new IllegalArgumentException("Evento sem eventoId ou ordemId.");
        }
        if (evento.itens() == null || evento.itens().isEmpty()) {
            throw new IllegalArgumentException("A lista de itens não pode estar vazia.");
        }
        for (ItemPedido item : evento.itens()) {
            if (item == null || item.codigoPeca() == null || item.codigoPeca().isBlank()) {
                throw new IllegalArgumentException("Item sem código de peça.");
            }
            if (item.quantidade() == null || item.quantidade() <= 0) {
                throw new IllegalArgumentException("A quantidade do item " + item.codigoPeca() + " deve ser maior que zero.");
            }
        }
    }
}
