package com.marcelo.order.kafka;

import java.util.UUID;

public record ReservaCancelada(UUID eventoId, UUID ordemId) {
}
