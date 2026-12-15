package com.marcelo.order.dtos;


import com.marcelo.order.domain.ItemOrder;
import com.marcelo.order.domain.Order;

import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        String tag,
        String status,
        List<ItemOrder> itens,
        String createdAt,
        String motivoRejeicao
) {
    public static OrderResponse of(Order o) {
        return new OrderResponse(o.getId(), o.getEquipamentoTag(), o.getStatus().name(), o.getItens(),
                o.getCriadaEm().toString(), o.getMotivoRejeicao());
    }
}
