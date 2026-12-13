package com.marcelo.order.kafka;

import java.util.List;
import java.util.UUID;

public record RespostaReserva(UUID ordemId, UUID reservaId, List<Item> itens, String motivo, String codigoPecaFaltante) {}
