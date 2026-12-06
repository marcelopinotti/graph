package com.marcelo.order.kafka;

import java.util.List;
import java.util.UUID;


public record ReservaSolicitada(UUID ordemId, List<Item> itens) {
}
