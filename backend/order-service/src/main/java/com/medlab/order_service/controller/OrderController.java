package com.medlab.order_service.controller;

import com.medlab.order_service.dto.CreateOrderRequest;
import com.medlab.order_service.dto.OrderResponse;
import com.medlab.order_service.dto.CancelledOrderResponse;
import com.medlab.order_service.entity.Order;
import com.medlab.order_service.enums.OrderStatus;
import com.medlab.order_service.service.OrderService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    // FIX: removed ROLE_ prefix throughout — JwtFilter stores plain strings e.g. "PATIENT"
    // hasAnyAuthority('ROLE_PATIENT') would look for ROLE_PATIENT but finds PATIENT → 403

    @PostMapping("/addOrder")
    @PreAuthorize("hasAnyAuthority('PATIENT','LAB_TECH')")
    public ResponseEntity<OrderResponse> addOrder(
            @RequestBody CreateOrderRequest request) {
        OrderResponse response = orderService.createOrder(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/viewOrder/{id}")
    @PreAuthorize("hasAnyAuthority('PATIENT','LAB_TECH')")
    public ResponseEntity<?> viewOrder(@PathVariable Long id) {
        Order order = orderService.getOrderById(id);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return ResponseEntity.ok(
                    new CancelledOrderResponse(
                            order.getId(),
                            order.getOrderNumber(),
                            order.getStatus().name(),
                            "This order has been cancelled"
                    )
            );
        }
        return ResponseEntity.ok(order);
    }

    @PostMapping("/collectSample/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<String> collectSample(
            @PathVariable Long id,
            @RequestParam Long collectedBy) {
        orderService.collectSample(id, collectedBy);
        return ResponseEntity.ok("Sample collected successfully");
    }

    @PostMapping("/cancelOrder/{id}")
    @PreAuthorize("hasAnyAuthority('PATIENT','LAB_TECH')")
    public ResponseEntity<String> cancelOrder(@PathVariable Long id) {
        orderService.cancelOrder(id);
        return ResponseEntity.ok("Order cancelled successfully");
    }
}