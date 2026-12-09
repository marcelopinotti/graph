package com.marcelo.app.estoque;

import com.marcelo.app.estoque.domain.Saldo;
import com.marcelo.app.estoque.service.ReservaService;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ReservaServiceTest {

    private final Map<String, Saldo> saldos = Map.of("A", new Saldo("A", 5), "B", new Saldo("B", 1));

    @Test
    void reservaQuandoTodosTemSaldo() {
        assertNull(ReservaService.recusa(Map.of("A", 5, "B", 1), saldos));
    }

    @Test
    void recusaQuandoFaltaSaldoOuPeca() {
        assertEquals("A", ReservaService.recusa(Map.of("A", 6), saldos).codigoPeca());
        assertEquals("X", ReservaService.recusa(Map.of("X", 1), saldos).codigoPeca());
    }
}
