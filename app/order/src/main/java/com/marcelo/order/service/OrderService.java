package com.marcelo.order.service;

import com.marcelo.order.domain.ItemOrder;
import com.marcelo.order.domain.Order;
import com.marcelo.order.domain.StatusOrder;
import com.marcelo.order.dtos.OrderRequest;
import com.marcelo.order.dtos.OrderResponse;
import com.marcelo.order.repository.OrderRepository;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository repository;

    public OrderService(OrderRepository repository) {
        this.repository = repository;
    }

    public OrderResponse createOrder(OrderRequest order) {
        Order entity = new Order();
        entity.setEquipamentoTag(order.equipamentoTag());
        entity.setStatus(StatusOrder.valueOf(order.status()));
        entity.setCriadaEm(OffsetDateTime.now());
        if (order.itens() != null) {
            for (ItemOrder item : order.itens()) {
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

}
