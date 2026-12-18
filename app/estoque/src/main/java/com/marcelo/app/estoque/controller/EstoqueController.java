package com.marcelo.app.estoque.controller;

import com.marcelo.app.estoque.domain.Reserva;
import com.marcelo.app.estoque.domain.Saldo;
import com.marcelo.app.estoque.repository.ReservaRepository;
import com.marcelo.app.estoque.repository.SaldoRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

// Só leitura: para conferir o saldo antes e depois de uma ordem.
@RestController
public class EstoqueController {

    private final SaldoRepository saldos;
    private final ReservaRepository reservas;

    public EstoqueController(SaldoRepository saldos, ReservaRepository reservas) {
        this.saldos = saldos;
        this.reservas = reservas;
    }

    @GetMapping("/saldos")
    public List<Saldo> saldos() {
        return saldos.findAll();
    }

    // O que foi descontado (RESERVADA), recusado ou devolvido (CANCELADA) para a ordem.
    @GetMapping("/reservas")
    @Transactional(readOnly = true)
    public List<Reserva> reservas(@RequestParam UUID ordemId) {
        return reservas.findByOrdemId(ordemId);
    }
}
