package com.marcelo.app.estoque.repository;

import com.marcelo.app.estoque.domain.Saldo;
import org.springframework.data.jpa.repository.JpaRepository;


public interface SaldoRepository extends JpaRepository<Saldo, String> {
}
