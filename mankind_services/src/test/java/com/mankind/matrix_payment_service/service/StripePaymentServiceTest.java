package com.mankind.matrix_payment_service.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mankind.matrix_payment_service.exception.StripePaymentException;
import com.mankind.matrix_payment_service.model.Payment;
import com.mankind.matrix_payment_service.model.PaymentProvider;
import com.mankind.matrix_payment_service.model.PaymentStatus;
import com.mankind.matrix_payment_service.repository.PaymentRepository;
import com.stripe.model.PaymentIntent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StripePaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private StripePaymentService stripePaymentService;





    @Test
    void createPaymentIntent_WhenAmountIsZero_RejectsPayment() {
        assertInvalidPaymentAmount("0.00");
    }

    @Test
    void createPaymentIntent_WhenAmountIsNegative_RejectsPayment() {
        assertInvalidPaymentAmount("-10.00");
    }

    private void assertInvalidPaymentAmount(String amount) {
        var request = com.mankind.matrix_payment_service.dto.CreatePaymentIntentRequest.builder()
                .userId("101")
                .amount(new BigDecimal(amount))
                .currency("USD")
                .provider(PaymentProvider.STRIPE)
                .automaticPaymentMethods(true)
                .build();

        try (MockedStatic<PaymentIntent> stripeMock = mockStatic(PaymentIntent.class)) {
            StripePaymentException exception = assertThrows(
                    StripePaymentException.class,
                    () -> stripePaymentService.createPaymentIntent(request)
            );

            assertTrue(
                    exception.getMessage().contains("Invalid payment amount"),
                    "Expected invalid amount error, but received: "
                            + exception.getMessage()
            );

            stripeMock.verifyNoInteractions();
        }

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void createPaymentIntent_WhenAmountHasFractionalCents_RejectsPayment() {
        var request = com.mankind.matrix_payment_service.dto.CreatePaymentIntentRequest.builder()
                .userId("101")
                .amount(new BigDecimal("115.999"))
                .currency("USD")
                .provider(PaymentProvider.STRIPE)
                .automaticPaymentMethods(true)
                .build();

        try (MockedStatic<PaymentIntent> stripeMock = mockStatic(PaymentIntent.class)) {
            StripePaymentException exception = assertThrows(
                    StripePaymentException.class,
                    () -> stripePaymentService.createPaymentIntent(request)
            );

            assertTrue(
                    exception.getMessage().contains("Invalid payment amount"),
                    "Expected explicit amount validation, but received: "
                            + exception.getMessage()
            );

            stripeMock.verifyNoInteractions();
        }

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void verifyPaymentWithStripe_WhenStripePaymentMatchesDatabase_Succeeds()
            throws Exception {
        String intentId = "pi_valid_payment";

        Payment payment = Payment.builder()
                .id(3L)
                .stripePaymentIntentId(intentId)
                .userId("101")
                .amount(new BigDecimal("115.00"))
                .currency("USD")
                .provider(PaymentProvider.STRIPE)
                .status(PaymentStatus.PENDING)
                .build();

        PaymentIntent stripeIntent = mock(PaymentIntent.class);

        when(stripeIntent.getStatus()).thenReturn("succeeded");
        when(stripeIntent.getAmount()).thenReturn(11500L);
        when(stripeIntent.getCurrency()).thenReturn("usd");

        when(paymentRepository.findByStripePaymentIntentId(intentId))
                .thenReturn(Optional.of(payment));

        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        try (MockedStatic<PaymentIntent> stripeMock = mockStatic(PaymentIntent.class)) {
            stripeMock.when(() -> PaymentIntent.retrieve(intentId))
                    .thenReturn(stripeIntent);

            var response = stripePaymentService.verifyPaymentWithStripe(intentId);

            assertNotNull(response);
            assertTrue(response.isPaymentSucceeded());
            assertEquals(PaymentStatus.SUCCEEDED, response.getStatus());
            assertEquals(new BigDecimal("115.00"), response.getAmount());
            assertEquals("USD", response.getCurrency());
            assertEquals(intentId, response.getStripePaymentIntentId());
        }

        assertEquals(PaymentStatus.SUCCEEDED, payment.getStatus());
        verify(paymentRepository).save(payment);
    }

    @Test
    void verifyPaymentWithStripe_WhenStripeCurrencyDiffersFromDatabase_RejectsPayment()
            throws Exception {
        String intentId = "pi_currency_mismatch";

        Payment payment = Payment.builder()
                .id(2L)
                .stripePaymentIntentId(intentId)
                .userId("101")
                .amount(new BigDecimal("115.00"))
                .currency("USD")
                .provider(PaymentProvider.STRIPE)
                .status(PaymentStatus.PENDING)
                .build();

        PaymentIntent stripeIntent = mock(PaymentIntent.class);

        when(stripeIntent.getStatus()).thenReturn("succeeded");
        when(stripeIntent.getAmount()).thenReturn(11500L);
        when(stripeIntent.getCurrency()).thenReturn("eur");

        when(paymentRepository.findByStripePaymentIntentId(intentId))
                .thenReturn(Optional.of(payment));

        lenient().when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        try (MockedStatic<PaymentIntent> stripeMock = mockStatic(PaymentIntent.class)) {
            stripeMock.when(() -> PaymentIntent.retrieve(intentId))
                    .thenReturn(stripeIntent);

            assertThrows(
                    StripePaymentException.class,
                    () -> stripePaymentService.verifyPaymentWithStripe(intentId)
            );
        }

        assertEquals(PaymentStatus.PENDING, payment.getStatus());
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void verifyPaymentWithStripe_WhenStripeAmountDiffersFromDatabase_RejectsPayment() throws Exception {
        String intentId = "pi_amount_mismatch";

        Payment payment = Payment.builder()
                .id(1L)
                .stripePaymentIntentId(intentId)
                .userId("101")
                .amount(new BigDecimal("115.00"))
                .currency("USD")
                .provider(PaymentProvider.STRIPE)
                .status(PaymentStatus.PENDING)
                .build();

        PaymentIntent stripeIntent = mock(PaymentIntent.class);

        when(stripeIntent.getStatus()).thenReturn("succeeded");
        when(stripeIntent.getAmount()).thenReturn(10000L);
        lenient().when(stripeIntent.getCurrency()).thenReturn("usd");

        when(paymentRepository.findByStripePaymentIntentId(intentId))
                .thenReturn(Optional.of(payment));

        lenient().when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        try (MockedStatic<PaymentIntent> stripeMock = mockStatic(PaymentIntent.class)) {
            stripeMock.when(() -> PaymentIntent.retrieve(intentId))
                    .thenReturn(stripeIntent);

            assertThrows(
                    StripePaymentException.class,
                    () -> stripePaymentService.verifyPaymentWithStripe(intentId)
            );
        }

        assertEquals(PaymentStatus.PENDING, payment.getStatus());
        verify(paymentRepository, never()).save(any(Payment.class));
    }
}
