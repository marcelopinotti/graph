package com.marcelo.order.service;

import com.marcelo.order.catalogo.CatalogoClient;
import com.marcelo.order.catalogo.PecaDto;
import com.marcelo.order.domain.ItemOrder;
import com.marcelo.order.domain.Order;
import com.marcelo.order.domain.StatusOrder;
import com.marcelo.order.dtos.OrderRequest;
import com.marcelo.order.dtos.OrderResponse;
import com.marcelo.order.kafka.OrderPublisher;
import com.marcelo.order.kafka.RespostaReserva;
import com.marcelo.order.repository.OrderRepository;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository repository;

    private final CatalogoClient catalogoClient;

    private final OrderPublisher publisher;

    @Value("${ordem.timeout}")
    private Duration timeout = Duration.ofMinutes(5);

    public OrderService(OrderRepository repository, CatalogoClient catalogoClient, OrderPublisher publisher) {
        this.repository = repository;
        this.catalogoClient = catalogoClient;
        this.publisher = publisher;
    }
    @Transactional
    public OrderResponse createOrder(@NonNull OrderRequest order) {
        Order entity = new Order();
        entity.setEquipamentoTag(order.equipamentoTag());
        entity.setStatus(StatusOrder.PENDING);
        entity.setCriadaEm(OffsetDateTime.now(ZoneId.of("America/Sao_Paulo")));
        if (order.itens() != null) {
            for (ItemOrder item : order.itens()) {
                if (catalogoClient.getPeca(item.getCodigoPeca()).isEmpty()) {
                    throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                            "Peça não encontrada no catálogo: " + item.getCodigoPeca());
                }
                ItemOrder newItem = new ItemOrder();
                newItem.setCodigoPeca(item.getCodigoPeca());
                newItem.setQuantidade(item.getQuantidade());
                entity.addItem(newItem);
            }
        }
        Order savedOrder = repository.save(entity);
        publisher.reservaSolicitada(savedOrder);
        log.info("SAGA ordem={} | PENDING | → reserva-solicitada {}", curto(savedOrder.getId()), itens(savedOrder));
        return OrderResponse.of(savedOrder);
    }

    public OrderResponse findOrderById(UUID id) {
        return repository.findById(id)
                .map(OrderResponse::of)
                .orElse(null);
    }





    // aprovar ou rejeitar

    @Transactional
    public void aprovar(UUID ordemId) {
        Order order = pendente(ordemId);
        if (order == null) return;
        order.setStatus(StatusOrder.APPROVED);
        log.info("SAGA ordem={} | ← pecas-reservadas | APPROVED", curto(ordemId));
    }

    // Sem saldo: troca a peça que faltou pela primeira equivalente e pede a reserva de novo.
    // Uma troca por item; se não houver equivalente ou o item já foi trocado, rejeita.
    @Transactional
    public void reservaRecusada(RespostaReserva resposta) {
        Order order = pendente(resposta.ordemId());
        if (order == null) return;
        log.info("SAGA ordem={} | ← reserva-recusada | {}", curto(order.getId()), resposta.motivo());

        ItemOrder item = order.getItens().stream()
                .filter(i -> i.getCodigoPeca().equals(resposta.codigoPecaFaltante()))
                .findFirst().orElse(null);
        if (item == null) {
            // a peça não está mais na ordem: resposta de uma tentativa anterior (ou duplicada)
            log.info("SAGA ordem={} | recusa de {} ignorada, peça já trocada", curto(order.getId()), resposta.codigoPecaFaltante());
            return;
        }
        if (item.getCodigoOriginal() != null) {
            rejeitar(order, resposta.motivo() + " Equivalente " + item.getCodigoPeca() + " também sem saldo.");
            return;
        }
        List<PecaDto> equivalentes = catalogoClient.getPeca(item.getCodigoPeca()).map(PecaDto::equivalentes).orElse(List.of());
        if (equivalentes == null || equivalentes.isEmpty()) {
            rejeitar(order, resposta.motivo() + " Sem peça equivalente.");
            return;
        }
        item.setCodigoOriginal(item.getCodigoPeca());
        item.setCodigoPeca(equivalentes.getFirst().codigo());
        publisher.reservaSolicitada(order);
        log.info("SAGA ordem={} | troca {} pela equivalente {} | → reserva-solicitada {}",
                curto(order.getId()), item.getCodigoOriginal(), item.getCodigoPeca(), itens(order));
    }

    // Compensação a pedido: o estoque devolve o saldo que tiver debitado para a ordem.
    // PENDING também pode: se a reserva chegar depois, o estoque já tem o marcador e ignora.
    @Transactional
    public OrderResponse cancelar(UUID ordemId) {
        Order order = repository.findById(ordemId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ordem não encontrada."));
        if (order.getStatus() == StatusOrder.REJECTED || order.getStatus() == StatusOrder.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ordem já está " + order.getStatus() + ".");
        }
        log.info("SAGA ordem={} | cancelada ({} → CANCELLED) | → reserva-cancelada (o estoque devolve o saldo)",
                curto(ordemId), order.getStatus());
        order.setStatus(StatusOrder.CANCELLED);
        publisher.reservaCancelada(order);
        return OrderResponse.of(order);
    }

    // Timeout da saga: ordem PENDING há mais que `timeout` vira REJECTED e avisa o estoque.
    // ponytail: uma transação pro lote todo; um conflito de versão desfaz o lote e a próxima rodada tenta de novo.
    @Scheduled(fixedDelayString = "${ordem.timeout-check:PT30S}")
    @Transactional
    public void expirarPendentes() {
        expirarPendentes(OffsetDateTime.now());
    }

    @Transactional
    public void expirarPendentes(OffsetDateTime agora) {
        for (Order order : repository.findByStatusAndCriadaEmBefore(StatusOrder.PENDING, agora.minus(timeout))) {
            rejeitar(order, "Sem resposta do estoque em " + timeout.toMinutes() + " min.");
            publisher.reservaCancelada(order);
            log.info("SAGA ordem={} | timeout | → reserva-cancelada (o estoque devolve o que tiver debitado)", curto(order.getId()));
        }
    }

    private void rejeitar(Order order, String motivo) {
        order.setStatus(StatusOrder.REJECTED);
        order.setMotivoRejeicao(motivo);
        log.info("SAGA ordem={} | REJECTED | {}", curto(order.getId()), motivo);
    }

    private Order pendente(UUID ordemId) {
        Order order = repository.findById(ordemId).orElse(null);
        if (order == null) {
            log.warn("SAGA ordem={} | não encontrada, resposta ignorada", curto(ordemId));
            return null;
        }
        if (order.getStatus() != StatusOrder.PENDING) {
            log.info("SAGA ordem={} | resposta do estoque ignorada: ordem já está {}", curto(ordemId), order.getStatus());
            return null;
        }
        return order;
    }

    // Só os 8 primeiros caracteres do UUID: dá para ler e seguir no log; o id inteiro está no GET /orders.
    private static String curto(UUID id) {
        return id.toString().substring(0, 8);
    }

    private static String itens(Order order) {
        return order.getItens().stream()
                .map(i -> i.getCodigoPeca() + " x" + i.getQuantidade())
                .collect(java.util.stream.Collectors.joining(", ", "[", "]"));
    }
}
