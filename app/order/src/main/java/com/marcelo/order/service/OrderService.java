package com.marcelo.order.service;

import com.marcelo.order.catalogo.CatalogoClient;
import com.marcelo.order.catalogo.PecaDto;
import com.marcelo.order.domain.ItemOrder;
import com.marcelo.order.domain.Order;
import com.marcelo.order.domain.StatusOrder;
import com.marcelo.order.dtos.OrderRequest;
import com.marcelo.order.dtos.OrderResponse;
import com.marcelo.order.kafka.OrderPublisher;
import com.marcelo.order.repository.OrderRepository;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository repository;

    private final CatalogoClient catalogoClient;

    private final OrderPublisher publisher;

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
        return new OrderResponse(
                savedOrder.getId(),
                savedOrder.getEquipamentoTag(),
                savedOrder.getStatus().name(),
                savedOrder.getItens(),
                savedOrder.getCriadaEm().toString(),
                savedOrder.getMotivoRejeicao()

        );
    }

    public OrderResponse findOrderById(UUID id) {
        return repository.findById(id)
                .map(order -> new OrderResponse(
                        order.getId(),
                        order.getEquipamentoTag(),
                        order.getStatus().name(),
                        order.getItens(),
                        order.getCriadaEm().toString(),
                        order.getMotivoRejeicao()
                ))
                .orElse(null);
    }


    public PecaDto buscarPeca(String codigo) {
        Optional<PecaDto> peca = catalogoClient.getPeca(codigo);
        return peca.orElseThrow(() -> new RuntimeException("Peça não encontrada"));
    }


   public List<PecaDto> buscarEquivalentes(String codigo) {
        Optional<PecaDto> peca = catalogoClient.getPeca(codigo);
        if (peca.isPresent()) {
            return peca.get().equivalentes();
        }
        return List.of();
    }

    // aprovar ou rejeitar

    @Transactional
    public void aprovar(UUID ordemId) {
        Order order = pendente(ordemId);
        if (order == null) return;
        order.setStatus(StatusOrder.APPROVED);
    }

    @Transactional
    public void rejeitar(UUID ordemId, String motivo) {
        Order order = pendente(ordemId);
        if (order == null) return;
        order.setStatus(StatusOrder.REJECTED);
        order.setMotivoRejeicao(motivo);
    }

    private Order pendente(UUID ordemId) {
        Order order = repository.findById(ordemId).orElse(null);
        if (order == null) {
            log.warn("ordem {} não encontrada, resposta ignorada", ordemId);
            return null;
        }
        return order.getStatus() == StatusOrder.PENDING ? order : null;
    }
}
