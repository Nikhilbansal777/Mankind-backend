package com.mankind.matrix_payment_service.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mankind.matrix_payment_service.dto.CreatePaymentIntentRequest;
import com.mankind.matrix_payment_service.dto.PaymentIntentResponse;
import com.mankind.matrix_payment_service.dto.PaymentVerificationRequest;
import com.mankind.matrix_payment_service.dto.PaymentVerificationResponse;
import com.mankind.matrix_payment_service.model.Payment;
import com.mankind.matrix_payment_service.model.PaymentProvider;
import com.mankind.matrix_payment_service.model.PaymentStatus;
import com.mankind.matrix_payment_service.repository.PaymentRepository;
import com.mankind.matrix_payment_service.exception.ProviderNotImplementedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("paymentModuleService")
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private static final ObjectMapper METADATA_MAPPER = new ObjectMapper();

    private final PaymentRepository paymentRepository;
    private final StripePaymentService stripePaymentService;

    @Transactional
    public PaymentIntentResponse createPaymentIntent(CreatePaymentIntentRequest request) {
        log.info("Creating payment intent for provider: {}, user: {}, amount: {} {}",
                request.getProvider(), request.getUserId(), request.getAmount(), request.getCurrency());

        return switch (request.getProvider()) {
            case STRIPE -> stripePaymentService.createPaymentIntent(request);
            default -> throw new ProviderNotImplementedException(
                    "Payment provider not implemented: " + request.getProvider());
        };
    }



    public PaymentIntentResponse getPaymentIntent(String stripePaymentIntentId) {
        Payment payment = paymentRepository.findByStripePaymentIntentId(stripePaymentIntentId)
                .orElseThrow(() -> new RuntimeException("Payment not found: " + stripePaymentIntentId));

        return PaymentIntentResponse.builder()
                .id(payment.getId())
                .stripePaymentIntentId(payment.getStripePaymentIntentId())
                .userId(payment.getUserId())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .provider(payment.getProvider())
                .status(payment.getStatus())
                .description(payment.getDescription())
                .createdAt(payment.getCreatedAt())
                .updatedAt(payment.getUpdatedAt())
                .build();
    }


    private void validatePaymentOrderIdentity(Payment payment, String requestedOrderId) {
        if (requestedOrderId == null || requestedOrderId.isBlank()) {
            throw new IllegalArgumentException("Order ID is required for payment verification");
        }

        String metadata = payment.getMetadata();

        if (metadata == null || metadata.isBlank()) {
            throw new IllegalArgumentException("Payment order metadata is missing");
        }

        try {
            JsonNode metadataNode = METADATA_MAPPER.readTree(metadata);
            JsonNode orderIdNode = metadataNode.path("order_id");

            if (!orderIdNode.isTextual()
                    || !requestedOrderId.equals(orderIdNode.asText())) {
                throw new IllegalArgumentException(
                        "Payment intent does not belong to the requested order");
            }

        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            throw new IllegalArgumentException(
                    "Invalid payment order metadata", exception);
        }
    }

    public PaymentVerificationResponse verifyPayment(PaymentVerificationRequest request) {
        log.info("Verifying payment for order: {}, payment intent: {}", 
                request.getOrderId(), request.getPaymentIntentId());

        // Find payment by payment intent ID
        Payment payment = paymentRepository.findByStripePaymentIntentId(request.getPaymentIntentId())
                .orElseThrow(() -> new RuntimeException("Payment not found: " + request.getPaymentIntentId()));

        if (payment.getProvider() == PaymentProvider.STRIPE) {
            validatePaymentOrderIdentity(payment, request.getOrderId());
        }

        // Verify payment based on provider
        PaymentVerificationResponse response = switch (payment.getProvider()) {
            case STRIPE -> stripePaymentService.verifyPaymentWithStripe(request.getPaymentIntentId());
            default -> throw new ProviderNotImplementedException(
                    "Payment provider not supported for verification: " + payment.getProvider());
        };

        // Create a new response with the orderId included
        PaymentVerificationResponse finalResponse = PaymentVerificationResponse.builder()
                .id(response.getId())
                .stripePaymentIntentId(response.getStripePaymentIntentId())
                .userId(response.getUserId())
                .amount(response.getAmount())
                .currency(response.getCurrency())
                .provider(response.getProvider())
                .status(response.getStatus())
                .description(response.getDescription())
                .paymentSucceeded(response.isPaymentSucceeded())
                .orderId(request.getOrderId())
                .createdAt(response.getCreatedAt())
                .updatedAt(response.getUpdatedAt())
                .build();

        log.info("Payment verification completed for order {}: {}", request.getOrderId(), 
                finalResponse.isPaymentSucceeded() ? "SUCCESS" : "FAILED");

        return finalResponse;
    }
}
