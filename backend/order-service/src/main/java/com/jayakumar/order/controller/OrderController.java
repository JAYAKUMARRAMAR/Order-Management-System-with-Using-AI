package com.jayakumar.order.controller;

import com.jayakumar.order.dto.OrderRequest;
import com.jayakumar.order.dto.OrderResponse;
import com.jayakumar.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse createOrder(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody OrderRequest request) {

        String authorization = "Bearer " + jwt.getTokenValue();

        return orderService.createOrder(
                customerId(jwt),
                request,
                authorization
        );
    }

    @GetMapping
    public List<OrderResponse> getOrders(
            @AuthenticationPrincipal Jwt jwt) {

        return orderService.getOrdersByCustomerId(customerId(jwt));
    }

    @GetMapping("/{id}")
    public OrderResponse getOrderById(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {

        return orderService.getOrderById(customerId(jwt), id);
    }

    @PutMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelOrder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {

        orderService.cancelOrder(customerId(jwt), id);
    }

    private static Long customerId(Jwt jwt) {
        return ((Number) jwt.getClaim("customerId")).longValue();
    }
}