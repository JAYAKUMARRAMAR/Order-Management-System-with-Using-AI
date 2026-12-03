package com.jayakumar.order.service;

import com.jayakumar.order.client.InventoryClient;
import com.jayakumar.order.client.ProductClient;
import com.jayakumar.order.dto.OrderRequest;
import com.jayakumar.order.entity.Order;
import com.jayakumar.order.exception.OrderNotFoundException;
import com.jayakumar.order.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private ProductClient productClient;
    @Mock
    private InventoryClient inventoryClient;

    private OrderServiceImpl orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderServiceImpl(orderRepository, productClient, inventoryClient);
    }

    @Test
    void createOrderUsesAuthenticatedCustomerId() {
        OrderRequest request = new OrderRequest();
        request.setItems(List.of());
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        orderService.createOrder(27L, request);

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderCaptor.capture());
        assertEquals(27L, orderCaptor.getValue().getCustomerId());
    }

    @Test
    void orderListingIsScopedToAuthenticatedCustomer() {
        when(orderRepository.findAllByCustomerId(27L)).thenReturn(List.of());

        assertEquals(List.of(), orderService.getOrdersByCustomerId(27L));

        verify(orderRepository).findAllByCustomerId(27L);
        verify(orderRepository, never()).findAll();
    }

    @Test
    void customerCanRetrieveTheirOwnOrder() {
        Order order = order(27L);
        when(orderRepository.findByIdAndCustomerId(9L, 27L)).thenReturn(Optional.of(order));

        assertEquals(9L, orderService.getOrderById(27L, 9L).getId());
    }

    @Test
    void customerCannotRetrieveAnotherCustomersOrder() {
        when(orderRepository.findByIdAndCustomerId(9L, 27L)).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () -> orderService.getOrderById(27L, 9L));
    }

    @Test
    void customerCannotCancelAnotherCustomersOrder() {
        when(orderRepository.findByIdAndCustomerId(9L, 27L)).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () -> orderService.cancelOrder(27L, 9L));
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void customerCanCancelTheirOwnOrder() {
        Order order = order(27L);
        when(orderRepository.findByIdAndCustomerId(9L, 27L)).thenReturn(Optional.of(order));

        orderService.cancelOrder(27L, 9L);

        assertEquals("CANCELLED", order.getStatus().name());
        verify(orderRepository).save(order);
    }

    private static Order order(Long customerId) {
        Order order = new Order();
        order.setId(9L);
        order.setCustomerId(customerId);
        order.setTotalAmount(BigDecimal.ZERO);
        return order;
    }
}
