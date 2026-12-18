package com.marcelo.app.estoque.repository;

import com.marcelo.app.estoque.domain.Reserva;
import com.marcelo.app.estoque.domain.StatusReserva;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ReservaRepository extends JpaRepository<Reserva, UUID> {

    List<Reserva> findByOrdemId(UUID ordemId);

    List<Reserva> findByOrdemIdAndStatus(UUID ordemId, StatusReserva status);

    boolean existsByOrdemIdAndStatus(UUID ordemId, StatusReserva status);
}
