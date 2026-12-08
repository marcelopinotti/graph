package com.marcelo.app.estoque.repository;

import com.marcelo.app.estoque.domain.Outbox;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<Outbox, UUID> {


    @Query("SELECT o FROM Outbox o WHERE o.publicadaEm IS NULL ORDER BY o.criadaEm ASC LIMIT 100")
    List<Outbox> findPending();

}
