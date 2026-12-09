package com.mankind.matrix_order_service.service;

import com.mankind.matrix_order_service.client.CartClient;
import com.mankind.matrix_order_service.client.CouponClient;
import com.mankind.matrix_order_service.client.PaymentClient;
import com.mankind.matrix_order_service.client.UserClient;
import com.mankind.matrix_order_service.dto.OrderResponseDTO;
import com.mankind.matrix_order_service.exception.AccessDeniedException;
import com.mankind.matrix_order_service.exception.CartValidationException;
import com.mankind.matrix_order_service.exception.OrderNotFoundException;
import com.mankind.matrix_order_service.model.Order;
import com.mankind.matrix_order_service.model.OrderItem;
import com.mankind.matrix_order_service.model.OrderStatusHistory;
import com.mankind.matrix_order_service.repository.OrderItemRepository;
import com.mankind.matrix_order_service.repository.OrderRepository;
import com.mankind.matrix_order_service.repository.OrderStatusHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Mock
    private CartClient cartClient;

    @Mock
    private CouponClient couponClient;

    @Mock
    private UserClient userClient;

    @Mock
    private PaymentClient paymentClient;

    @Mock
    private PaymentService paymentService;

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private OrderNumberGenerator orderNumberGenerator;

    @InjectMocks
    private OrderService orderService;

    private Order pendingOrder;

    @BeforeEach
    void setUp() {
        pendingOrder = Order.builder()
                .id(1L)
                .orderNumber("ORD-TEST-001")
                .userId("101")
                .cartId(10L)
                .status(Order.OrderStatus.PENDING)
                .paymentStatus(Order.PaymentStatus.PENDING)
                .subtotal(new BigDecimal("100.00"))
                .tax(new BigDecimal("10.00"))
                .discounts(BigDecimal.ZERO)
                .shippingValue(new BigDecimal("5.00"))
                .total(new BigDecimal("115.00"))
                .shippingAddressId(20L)
                .deliveryType(Order.DeliveryType.STANDARD)
                .notes("Test order")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }






    @Test
    void payOrder_WhenPaymentDetailsAreValid_ConfirmsOrder() {
        com.mankind.matrix_order_service.dto.PayOrderRequest request =
                com.mankind.matrix_order_service.dto.PayOrderRequest.builder()
                        .paymentIntentId("pi_valid_123")
                        .build();

        com.mankind.api.payment.dto.PaymentVerificationResponse verification =
                com.mankind.api.payment.dto.PaymentVerificationResponse.builder()
                        .stripePaymentIntentId("pi_valid_123")
                        .orderId("1")
                        .userId("101")
                        .amount(new BigDecimal("115.00"))
                        .currency("USD")
                        .paymentSucceeded(true)
                        .build();

        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(pendingOrder));

        when(currentUserService.getCurrentUserId())
                .thenReturn(101L);

        when(paymentClient.verifyPayment(any()))
                .thenReturn(verification);

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(orderItemRepository.findByOrderId(1L))
                .thenReturn(Collections.emptyList());

        OrderResponseDTO result = orderService.payOrder(1L, request);

        assertNotNull(result);
        assertEquals(Order.OrderStatus.CONFIRMED, pendingOrder.getStatus());
        assertEquals(Order.PaymentStatus.PAID, pendingOrder.getPaymentStatus());
        assertEquals("pi_valid_123", pendingOrder.getPaymentId());

        verify(orderRepository).save(pendingOrder);
    }

    @Test
    void payOrder_WhenVerifiedPaymentIntentDoesNotMatchRequest_RejectsPayment() {
        com.mankind.matrix_order_service.dto.PayOrderRequest request =
                com.mankind.matrix_order_service.dto.PayOrderRequest.builder()
                        .paymentIntentId("pi_requested_123")
                        .build();

        com.mankind.api.payment.dto.PaymentVerificationResponse verification =
                com.mankind.api.payment.dto.PaymentVerificationResponse.builder()
                        .stripePaymentIntentId("pi_different_999")
                        .orderId("1")
                        .userId("101")
                        .amount(new BigDecimal("115.00"))
                        .currency("USD")
                        .paymentSucceeded(true)
                        .build();

        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(pendingOrder));

        when(currentUserService.getCurrentUserId())
                .thenReturn(101L);

        when(paymentClient.verifyPayment(any()))
                .thenReturn(verification);

        lenient().when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertThrows(
                com.mankind.matrix_order_service.exception.PaymentServiceException.class,
                () -> orderService.payOrder(1L, request)
        );

        assertEquals(Order.OrderStatus.PENDING, pendingOrder.getStatus());
        assertEquals(Order.PaymentStatus.PENDING, pendingOrder.getPaymentStatus());

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void payOrder_WhenPaymentBelongsToAnotherUser_RejectsPayment() {
        com.mankind.matrix_order_service.dto.PayOrderRequest request =
                com.mankind.matrix_order_service.dto.PayOrderRequest.builder()
                        .paymentIntentId("pi_test_other_user")
                        .build();

        com.mankind.api.payment.dto.PaymentVerificationResponse verification =
                com.mankind.api.payment.dto.PaymentVerificationResponse.builder()
                        .stripePaymentIntentId("pi_test_other_user")
                        .orderId("1")
                        .userId("999")
                        .amount(new BigDecimal("115.00"))
                        .currency("USD")
                        .paymentSucceeded(true)
                        .build();

        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(pendingOrder));

        when(currentUserService.getCurrentUserId())
                .thenReturn(101L);

        when(paymentClient.verifyPayment(any()))
                .thenReturn(verification);

        lenient().when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertThrows(
                com.mankind.matrix_order_service.exception.PaymentServiceException.class,
                () -> orderService.payOrder(1L, request)
        );

        assertEquals(Order.OrderStatus.PENDING, pendingOrder.getStatus());
        assertEquals(Order.PaymentStatus.PENDING, pendingOrder.getPaymentStatus());

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void payOrder_WhenPaymentCurrencyIsNotUSD_RejectsPayment() {
        com.mankind.matrix_order_service.dto.PayOrderRequest request =
                com.mankind.matrix_order_service.dto.PayOrderRequest.builder()
                        .paymentIntentId("pi_test_currency")
                        .build();

        com.mankind.api.payment.dto.PaymentVerificationResponse verification =
                com.mankind.api.payment.dto.PaymentVerificationResponse.builder()
                        .stripePaymentIntentId("pi_test_currency")
                        .orderId("1")
                        .userId("101")
                        .amount(new BigDecimal("115.00"))
                        .currency("EUR")
                        .paymentSucceeded(true)
                        .build();

        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(pendingOrder));

        when(currentUserService.getCurrentUserId())
                .thenReturn(101L);

        when(paymentClient.verifyPayment(any()))
                .thenReturn(verification);

        lenient().when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertThrows(
                com.mankind.matrix_order_service.exception.PaymentServiceException.class,
                () -> orderService.payOrder(1L, request)
        );

        assertEquals(Order.OrderStatus.PENDING, pendingOrder.getStatus());
        assertEquals(Order.PaymentStatus.PENDING, pendingOrder.getPaymentStatus());

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void payOrder_WhenPaymentAmountDoesNotMatchOrderTotal_RejectsPayment() {
        com.mankind.matrix_order_service.dto.PayOrderRequest request =
                com.mankind.matrix_order_service.dto.PayOrderRequest.builder()
                        .paymentIntentId("pi_test_123")
                        .build();

        com.mankind.api.payment.dto.PaymentVerificationResponse verification =
                com.mankind.api.payment.dto.PaymentVerificationResponse.builder()
                        .stripePaymentIntentId("pi_test_123")
                        .orderId("1")
                        .userId("101")
                        .amount(new BigDecimal("100.00"))
                        .currency("USD")
                        .paymentSucceeded(true)
                        .build();

        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(pendingOrder));

        when(currentUserService.getCurrentUserId())
                .thenReturn(101L);

        when(paymentClient.verifyPayment(any()))
                .thenReturn(verification);

        lenient().when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertThrows(
                com.mankind.matrix_order_service.exception.PaymentServiceException.class,
                () -> orderService.payOrder(1L, request)
        );

        assertEquals(Order.OrderStatus.PENDING, pendingOrder.getStatus());
        assertEquals(Order.PaymentStatus.PENDING, pendingOrder.getPaymentStatus());

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void findOrderById_WhenOrderExists_ReturnsOrder() {
        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(pendingOrder));

        Order result = orderService.findOrderById(1L);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("ORD-TEST-001", result.getOrderNumber());
        assertEquals(Order.OrderStatus.PENDING, result.getStatus());

        verify(orderRepository).findById(1L);
    }

    @Test
    void findOrderById_WhenOrderDoesNotExist_ThrowsOrderNotFoundException() {
        when(orderRepository.findById(99L))
                .thenReturn(Optional.empty());

        OrderNotFoundException exception = assertThrows(
                OrderNotFoundException.class,
                () -> orderService.findOrderById(99L)
        );

        assertTrue(exception.getMessage().contains("99"));

        verify(orderRepository).findById(99L);
    }

    @Test
    void getOrderById_WhenOrderBelongsToCurrentUser_ReturnsResponse() {
        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(pendingOrder));
        when(currentUserService.getCurrentUserId())
                .thenReturn(101L);
        when(orderItemRepository.findByOrderId(1L))
                .thenReturn(Collections.emptyList());

        OrderResponseDTO result = orderService.getOrderById(1L);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("ORD-TEST-001", result.getOrderNumber());
        assertEquals(101L, result.getUserId());
        assertEquals("PENDING", result.getStatus());
        assertEquals("PENDING", result.getPaymentStatus());
        assertEquals(new BigDecimal("115.00"), result.getTotal());
        assertNotNull(result.getItems());
        assertTrue(result.getItems().isEmpty());

        verify(orderRepository).findById(1L);
        verify(currentUserService).getCurrentUserId();
        verify(orderItemRepository).findByOrderId(1L);
    }

    @Test
    void getOrderById_WhenOrderBelongsToAnotherUser_ThrowsAccessDeniedException() {
        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(pendingOrder));
        when(currentUserService.getCurrentUserId())
                .thenReturn(999L);

        assertThrows(
                AccessDeniedException.class,
                () -> orderService.getOrderById(1L)
        );

        verify(orderRepository).findById(1L);
        verify(currentUserService).getCurrentUserId();
        verifyNoInteractions(orderItemRepository);
    }

    @Test
    void cancelOrder_WhenPendingOrderBelongsToUser_CancelsOrder() {
        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(pendingOrder));
        when(currentUserService.getCurrentUserId())
                .thenReturn(101L);
        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(orderItemRepository.findByOrderId(1L))
                .thenReturn(Collections.emptyList());

        OrderResponseDTO result = orderService.cancelOrder(1L);

        assertNotNull(result);
        assertEquals("CANCELLED", result.getStatus());
        assertEquals(Order.OrderStatus.CANCELLED, pendingOrder.getStatus());
        assertNotNull(pendingOrder.getUpdatedAt());

        verify(orderRepository).findById(1L);
        verify(orderRepository).save(pendingOrder);
        verify(orderStatusHistoryRepository)
                .save(any(OrderStatusHistory.class));
        verify(orderItemRepository).findByOrderId(1L);
    }

    @Test
    void cancelOrder_WhenOrderIsNotPending_ThrowsCartValidationException() {
        pendingOrder.setStatus(Order.OrderStatus.CONFIRMED);

        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(pendingOrder));
        when(currentUserService.getCurrentUserId())
                .thenReturn(101L);

        CartValidationException exception = assertThrows(
                CartValidationException.class,
                () -> orderService.cancelOrder(1L)
        );

        assertTrue(exception.getMessage().contains("cannot be cancelled"));

        verify(orderRepository).findById(1L);
        verify(currentUserService).getCurrentUserId();
        verify(orderRepository, never()).save(any(Order.class));
        verify(orderStatusHistoryRepository, never())
                .save(any(OrderStatusHistory.class));
    }

    @Test
    void cancelOrder_WhenOrderBelongsToAnotherUser_ThrowsAccessDeniedException() {
        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(pendingOrder));
        when(currentUserService.getCurrentUserId())
                .thenReturn(999L);

        assertThrows(
                AccessDeniedException.class,
                () -> orderService.cancelOrder(1L)
        );

        verify(orderRepository).findById(1L);
        verify(currentUserService).getCurrentUserId();
        verify(orderRepository, never()).save(any(Order.class));
        verify(orderStatusHistoryRepository, never())
                .save(any(OrderStatusHistory.class));
    }

    @Test
    void createOrder_WhenExistingOrderIsPaid_RejectsModification() {

        pendingOrder.setStatus(Order.OrderStatus.CONFIRMED);
        pendingOrder.setPaymentStatus(Order.PaymentStatus.PAID);

        com.mankind.api.cart.dto.CartResponseDTO cart =
                mock(com.mankind.api.cart.dto.CartResponseDTO.class);

        com.mankind.matrix_order_service.dto.CreateOrderRequest request =
                mock(com.mankind.matrix_order_service.dto.CreateOrderRequest.class);

        when(currentUserService.getCurrentUserId()).thenReturn(101L);
        when(cartClient.getCurrentUserCart()).thenReturn(cart);

        when(cart.getId()).thenReturn(10L);
        when(cart.getStatus()).thenReturn("ACTIVE");
        when(cart.getItems()).thenReturn(Collections.emptyList());

        when(request.getShippingAddressId()).thenReturn(20L);
        when(request.getShippingValue()).thenReturn(new BigDecimal("5.00"));

        com.mankind.api.user.dto.AddressDTO address =
                mock(com.mankind.api.user.dto.AddressDTO.class);

        when(userClient.getAddressById(20L)).thenReturn(address);
        when(address.getUserId()).thenReturn(101L);

        when(orderRepository.findByCartId(10L))
                .thenReturn(Optional.of(pendingOrder));

        CartValidationException exception = assertThrows(
                CartValidationException.class,
                () -> orderService.createOrder(request)
        );

        assertTrue(exception.getMessage().contains("cannot be modified"));

        assertEquals(new BigDecimal("115.00"), pendingOrder.getTotal());
        assertEquals(Order.PaymentStatus.PAID, pendingOrder.getPaymentStatus());

        verify(orderRepository, never()).save(any(Order.class));
        verifyNoInteractions(orderItemRepository);
    }


    @Test
    void calculateOrderTotals_WhenCouponExceedsSubtotal_CapsDiscount()
            throws Exception {

        com.mankind.api.cart.dto.CartResponseDTO cart =
                mock(com.mankind.api.cart.dto.CartResponseDTO.class);

        com.mankind.api.cart.dto.CartItemResponseDTO item =
                mock(com.mankind.api.cart.dto.CartItemResponseDTO.class);

        when(cart.getItems()).thenReturn(java.util.List.of(item));
        when(item.getSubtotal()).thenReturn(100.00);

        com.mankind.api.coupon.dto.CouponDTO coupon =
                com.mankind.api.coupon.dto.CouponDTO.builder()
                        .type(com.mankind.api.coupon.dto.CouponDTO.CouponType.FIXED_AMOUNT)
                        .value(new BigDecimal("150.00"))
                        .build();

        when(couponClient.validateCoupon("SAVE150")).thenReturn(coupon);

        java.lang.reflect.Method method =
                OrderService.class.getDeclaredMethod(
                        "calculateOrderTotals",
                        com.mankind.api.cart.dto.CartResponseDTO.class,
                        String.class,
                        BigDecimal.class
                );

        method.setAccessible(true);

        Object calculation = method.invoke(
                orderService,
                cart,
                "SAVE150",
                BigDecimal.ZERO
        );

        java.lang.reflect.Method getDiscounts =
                calculation.getClass().getDeclaredMethod("getDiscounts");

        java.lang.reflect.Method getTax =
                calculation.getClass().getDeclaredMethod("getTax");

        java.lang.reflect.Method getTotal =
                calculation.getClass().getDeclaredMethod("getTotal");

        getDiscounts.setAccessible(true);
        getTax.setAccessible(true);
        getTotal.setAccessible(true);

        assertEquals(
                0,
                ((BigDecimal) getDiscounts.invoke(calculation))
                        .compareTo(new BigDecimal("100.00"))
        );

        assertEquals(
                0,
                ((BigDecimal) getTax.invoke(calculation))
                        .compareTo(BigDecimal.ZERO)
        );

        assertEquals(
                0,
                ((BigDecimal) getTotal.invoke(calculation))
                        .compareTo(BigDecimal.ZERO)
        );
    }

}