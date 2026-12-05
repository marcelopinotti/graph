package com.marcelo.order.dtos;

import com.marcelo.order.domain.ItemOrder;

import java.util.List;

public record OrderRequest(
        String equipamentoTag,
        String status,
        List<ItemOrder> itens) {
}
