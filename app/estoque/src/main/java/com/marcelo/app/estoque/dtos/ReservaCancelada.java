package com.marcelo.app.estoque.dtos;

import java.util.UUID;

public record ReservaCancelada(UUID eventoId, UUID ordemId) {
}
