package com.marcelo.app.estoque.dtos;

import java.util.List;
import java.util.UUID;

public record EventoPedido(UUID eventoId, UUID ordemId, List<ItemPedido> itens) {
}
