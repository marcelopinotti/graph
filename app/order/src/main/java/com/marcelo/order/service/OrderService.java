package com.marcelo.order.service;

import com.marcelo.order.catalogo.CatalogoClient;
import com.marcelo.order.catalogo.PecaDto;
import com.marcelo.order.domain.ItemOrder;
import com.marcelo.order.domain.Order;
import com.marcelo.order.domain.StatusOrder;
import com.marcelo.order.dtos.OrderRequest;
import com.marcelo.order.dtos.OrderResponse;
import com.marcelo.order.repository.OrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository repository;

    private final CatalogoClient catalogoClient;

    public OrderService(OrderRepository repository, CatalogoClient catalogoClient) {
        this.repository = repository;
        this.catalogoClient = catalogoClient;
    }

    public OrderResponse createOrder(OrderRequest order) {
        Order entity = new Order();
        entity.setEquipamentoTag(order.equipamentoTag());
        entity.setStatus(StatusOrder.PENDING); // nasce PENDING; muda via Kafka (pedido-confirmado)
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
        return new OrderResponse(
                savedOrder.getId(),
                savedOrder.getEquipamentoTag(),
                savedOrder.getStatus().name(),
                savedOrder.getItens(),
                savedOrder.getCriadaEm().toString()
        );
    }

    public OrderResponse findOrderById(UUID id) {
        return repository.findById(id)
                .map(order -> new OrderResponse(
                        order.getId(),
                        order.getEquipamentoTag(),
                        order.getStatus().name(),
                        order.getItens(),
                        order.getCriadaEm().toString()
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
}
