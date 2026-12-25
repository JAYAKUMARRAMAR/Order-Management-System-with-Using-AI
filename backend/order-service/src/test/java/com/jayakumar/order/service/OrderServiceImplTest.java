package com.jayakumar.order.service;

import com.jayakumar.order.client.InventoryClient;
import com.jayakumar.order.client.ProductClient;
import com.jayakumar.order.dto.OrderItemRequest;
import com.jayakumar.order.dto.OrderRequest;
import com.jayakumar.order.dto.ProductResponse;
import com.jayakumar.order.entity.Order;
import com.jayakumar.order.entity.OrderItem;
import com.jayakumar.order.entity.OrderStatus;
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
import static org.mockito.Mockito.times;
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
        String authorization = "Bearer test-token";
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(101L);
        item.setQuantity(2);
        OrderRequest request = new OrderRequest();
        request.setItems(List.of(item));
        ProductResponse product = new ProductResponse();
        product.setPrice(BigDecimal.valueOf(5));
        when(productClient.getProductById(101L, authorization)).thenReturn(product);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        orderService.createOrder(27L, request, authorization);

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderCaptor.capture());
        assertEquals(27L, orderCaptor.getValue().getCustomerId());
        verify(productClient).getProductById(101L, authorization);
        verify(inventoryClient).reserveStock(101L, 2, authorization);
    }

    @Test
    void orderListingIsScopedToAuthenticatedCustomer() {
        when(orderRepository.findAllByCustomerIdOrderByCreatedAtDesc(27L)).thenReturn(List.of());

        assertEquals(List.of(), orderService.getOrdersByCustomerId(27L));

        verify(orderRepository).findAllByCustomerIdOrderByCreatedAtDesc(27L);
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
    void missingOrderReturnsOrderNotFoundException() {
        when(orderRepository.findByIdAndCustomerId(9L, 27L)).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () -> orderService.cancelOrder(27L, 9L));
        verify(inventoryClient, never()).releaseStock(any(Long.class), any(Integer.class));
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void customerCanCancelTheirOwnOrder() {
        Order order = confirmedOrder(27L);
        when(orderRepository.findByIdAndCustomerId(9L, 27L)).thenReturn(Optional.of(order));

        orderService.cancelOrder(27L, 9L);

        assertEquals("CANCELLED", order.getStatus().name());
        verify(orderRepository).save(order);
    }

    @Test
    void confirmedOrderCancellationReleasesEveryItemAndCancelsOrder() {
        Order order = confirmedOrder(27L);
        when(orderRepository.findByIdAndCustomerId(9L, 27L)).thenReturn(Optional.of(order));

        orderService.cancelOrder(27L, 9L);

        verify(inventoryClient).releaseStock(101L, 2);
        verify(inventoryClient).releaseStock(102L, 3);
        verify(orderRepository).save(order);
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void repeatedCancellationDoesNotReleaseStockAgain() {
        Order order = confirmedOrder(27L);
        order.setStatus(OrderStatus.CANCELLED);
        when(orderRepository.findByIdAndCustomerId(9L, 27L)).thenReturn(Optional.of(order));

        orderService.cancelOrder(27L, 9L);

        verify(inventoryClient, never()).releaseStock(any(Long.class), any(Integer.class));
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void rejectedOrderIsNotCancelledThroughReleaseFlow() {
        Order order = confirmedOrder(27L);
        order.setStatus(OrderStatus.REJECTED);
        when(orderRepository.findByIdAndCustomerId(9L, 27L)).thenReturn(Optional.of(order));

        orderService.cancelOrder(27L, 9L);

        verify(inventoryClient, never()).releaseStock(any(Long.class), any(Integer.class));
        verify(orderRepository, never()).save(any(Order.class));
        assertEquals(OrderStatus.REJECTED, order.getStatus());
    }

    @Test
    void inventoryReleaseFailureDoesNotCancelOrder() {
        Order order = confirmedOrder(27L);
        when(orderRepository.findByIdAndCustomerId(9L, 27L)).thenReturn(Optional.of(order));
        when(inventoryClient.releaseStock(any(Long.class), any(Integer.class)))
                .thenAnswer(invocation -> {
                    Long productId = invocation.getArgument(0);
                    if (productId.equals(102L)) {
                        throw new RuntimeException("release failed");
                    }
                    return null;
                });

        assertThrows(RuntimeException.class, () -> orderService.cancelOrder(27L, 9L));

        verify(inventoryClient, times(1)).releaseStock(101L, 2);
        verify(inventoryClient, times(1)).releaseStock(102L, 3);
        verify(orderRepository, never()).save(any(Order.class));
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
    }

    private static Order order(Long customerId) {
        Order order = new Order();
        order.setId(9L);
        order.setCustomerId(customerId);
        order.setTotalAmount(BigDecimal.ZERO);
        return order;
    }

    private static Order confirmedOrder(Long customerId) {
        Order order = order(customerId);
        order.setStatus(OrderStatus.CONFIRMED);

        OrderItem firstItem = new OrderItem();
        firstItem.setProductId(101L);
        firstItem.setQuantity(2);
        firstItem.setOrder(order);

        OrderItem secondItem = new OrderItem();
        secondItem.setProductId(102L);
        secondItem.setQuantity(3);
        secondItem.setOrder(order);

        order.setItems(List.of(firstItem, secondItem));
        return order;
    }
}
