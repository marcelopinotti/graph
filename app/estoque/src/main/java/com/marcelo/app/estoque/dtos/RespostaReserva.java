package com.marcelo.app.estoque.dtos;

import java.util.List;
import java.util.UUID;

// Payload de pecas-reservadas e reserva-recusada. codigoPecaFaltante só vem na recusa.
public record RespostaReserva(UUID ordemId, UUID reservaId, List<ItemPedido> itens, String motivo, String codigoPecaFaltante) {
}
