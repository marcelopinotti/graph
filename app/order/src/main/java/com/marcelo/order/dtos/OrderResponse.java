package com.marcelo.order.dtos;


import com.marcelo.order.domain.ItemOrder;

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
}
