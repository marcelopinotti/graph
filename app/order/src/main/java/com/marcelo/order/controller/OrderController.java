package com.marcelo.order.controller;

import com.marcelo.order.dtos.OrderRequest;
import com.marcelo.order.dtos.OrderResponse;
import com.marcelo.order.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


import java.util.UUID;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(@RequestBody OrderRequest request) {
        return new ResponseEntity<>(service.createOrder(request), HttpStatus.CREATED);
    }


    // Dispara a compensação da saga: reserva-cancelada
    @PostMapping("/{id}/cancelar")
    public ResponseEntity<OrderResponse> cancelar(@PathVariable UUID id) {
        return new ResponseEntity<>(service.cancelar(id), HttpStatus.OK);
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getOrderById(@PathVariable UUID id) {
        return new ResponseEntity<>(service.findOrderById(id), HttpStatus.OK);
    }
}