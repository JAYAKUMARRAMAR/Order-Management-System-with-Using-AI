package com.jayakumar.order.service;

import com.jayakumar.order.dto.OrderRequest;
import com.jayakumar.order.dto.OrderResponse;
import java.util.List;

public interface OrderService {

    OrderResponse createOrder(
            Long customerId,
            OrderRequest request,
            String authorization
    );

    OrderResponse getOrderById(Long customerId, Long id);

    List<OrderResponse> getOrdersByCustomerId(Long customerId);

    void cancelOrder(Long customerId, Long id);
}
