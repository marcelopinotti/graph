package com.marcelo.order.repository;

import com.marcelo.order.domain.Order;
import com.marcelo.order.domain.StatusOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    List<Order> findByStatusAndCriadaEmBefore(StatusOrder status, OffsetDateTime limite);

}
