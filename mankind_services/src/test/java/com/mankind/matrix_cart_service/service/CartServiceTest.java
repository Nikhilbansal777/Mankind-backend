package com.mankind.matrix_cart_service.service;

import com.mankind.matrix_cart_service.client.ProductClient;
import com.mankind.api.product.dto.product.ProductResponseDTO;
import com.mankind.api.product.dto.inventory.InventoryResponseDTO;
import com.mankind.matrix_cart_service.dto.CartItemDTO;
import com.mankind.matrix_cart_service.model.CartItem;
import org.springframework.http.ResponseEntity;
import java.math.BigDecimal;
import com.mankind.matrix_product_service.service.CorporatePricingResolver;
import com.mankind.matrix_cart_service.dto.CartResponseDTO;
import com.mankind.matrix_cart_service.mapper.CartItemMapper;
import com.mankind.matrix_cart_service.mapper.CartMapper;
import com.mankind.matrix_cart_service.model.Cart;
import com.mankind.matrix_cart_service.model.CartStatus;
import com.mankind.matrix_cart_service.repository.CartItemRepository;
import com.mankind.matrix_cart_service.repository.CartRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Optional;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private CartMapper cartMapper;

    @Mock
    private CartItemMapper cartItemMapper;

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private ProductClient productClient;

    @Mock
    private CorporatePricingResolver corporatePricingResolver;

    @InjectMocks
    private CartService cartService;

    @Test
    void getCurrentUserOpenCart_shouldReturnNull_whenCartDoesNotExist() {
        // Arrange
        Long userId = 101L;

        when(currentUserService.getCurrentUserId()).thenReturn(userId);
        when(cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        )).thenReturn(Optional.empty());

        // Act
        CartResponseDTO result = cartService.getCurrentUserOpenCart();

        // Assert
        assertThat(result).isNull();

        verify(currentUserService).getCurrentUserId();
        verify(cartRepository)
                .findByUserIdAndStatus(userId, CartStatus.ACTIVE);

        verifyNoInteractions(cartMapper);
        verifyNoInteractions(productClient);
    }

    @Test
    void markCartAsConverted_shouldUpdateCartStatus() {
        // Arrange
        Long userId = 101L;
        Long orderId = 5001L;

        Cart cart = Cart.builder()
                .userId(userId)
                .status(CartStatus.ACTIVE)
                .cartItems(new ArrayList<>())
                .build();

        CartResponseDTO responseDTO = mock(CartResponseDTO.class);

        when(currentUserService.getCurrentUserId()).thenReturn(userId);
        when(cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        )).thenReturn(Optional.of(cart));

        when(cartRepository.save(cart)).thenReturn(cart);
        when(cartMapper.toResponseDTO(cart)).thenReturn(responseDTO);

        // Act
        CartResponseDTO result = cartService.markCartAsConverted(orderId);

        // Assert
        assertThat(result).isSameAs(responseDTO);
        assertThat(cart.getStatus()).isEqualTo(CartStatus.CONVERTED);

        verify(cartRepository).save(cart);
        verify(cartMapper).toResponseDTO(cart);
    }

    @Test
    void markCartAsConverted_shouldThrowException_whenActiveCartDoesNotExist() {
        // Arrange
        Long userId = 101L;
        Long orderId = 5001L;

        when(currentUserService.getCurrentUserId()).thenReturn(userId);
        when(cartRepository.findByUserIdAndStatus(
                userId,
                CartStatus.ACTIVE
        )).thenReturn(Optional.empty());

        // Act and Assert
        assertThatThrownBy(() ->
                cartService.markCartAsConverted(orderId)
        )
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("No active cart found for user");

        verify(cartRepository, never()).save(any());
        verifyNoInteractions(cartMapper);
    }


    @Test
    void corporatePriceIsAppliedWhenAddingNewItem() {
        Long userId = 101L;
        Long productId = 200L;
        Long cartId = 300L;

        ProductResponseDTO product = new ProductResponseDTO();
        product.setActive(true);

        InventoryResponseDTO inventory = new InventoryResponseDTO();
        inventory.setPrice(new BigDecimal("100.00"));
        inventory.setCurrency("USD");
        inventory.setAvailableQuantity(BigDecimal.TEN);

        Cart cart = Cart.builder()
                .id(cartId)
                .userId(userId)
                .status(CartStatus.ACTIVE)
                .cartItems(new ArrayList<>())
                .build();

        when(currentUserService.getCurrentUserId()).thenReturn(userId);
        when(productClient.getProductById(productId))
                .thenReturn(ResponseEntity.ok(product));
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE))
                .thenReturn(Optional.of(cart));
        when(productClient.getInventoryByProductId(productId))
                .thenReturn(ResponseEntity.ok(inventory));
        when(cartItemRepository.findByCartIdAndProductId(cartId, productId))
                .thenReturn(null);
        when(corporatePricingResolver.resolvePrice(
                productId, new BigDecimal("100.00"), "USD"))
                .thenReturn(new BigDecimal("75.00"));
        when(cartMapper.toResponseDTO(cart)).thenReturn(mock(CartResponseDTO.class));
        when(productClient.reserveStockForCart(
                eq(productId), any(BigDecimal.class), eq(userId), eq(cartId)))
                .thenReturn(ResponseEntity.ok(inventory));

        cartService.addItemToCart(
                CartItemDTO.builder().productId(productId).quantity(2).build());

        assertThat(cart.getCartItems()).hasSize(1);
        assertThat(cart.getCartItems().get(0).getPrice()).isEqualTo(75.00);
        verify(corporatePricingResolver)
                .resolvePrice(productId, new BigDecimal("100.00"), "USD");
    }

    @Test
    void regularPriceIsRetainedWhenResolverReturnsRegularPrice() {
        Long userId = 101L;
        Long productId = 201L;
        Long cartId = 301L;

        ProductResponseDTO product = new ProductResponseDTO();
        product.setActive(true);

        InventoryResponseDTO inventory = new InventoryResponseDTO();
        inventory.setPrice(new BigDecimal("45.50"));
        inventory.setCurrency("USD");
        inventory.setAvailableQuantity(BigDecimal.TEN);

        Cart cart = Cart.builder()
                .id(cartId)
                .userId(userId)
                .status(CartStatus.ACTIVE)
                .cartItems(new ArrayList<>())
                .build();

        when(currentUserService.getCurrentUserId()).thenReturn(userId);
        when(productClient.getProductById(productId))
                .thenReturn(ResponseEntity.ok(product));
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE))
                .thenReturn(Optional.of(cart));
        when(productClient.getInventoryByProductId(productId))
                .thenReturn(ResponseEntity.ok(inventory));
        when(cartItemRepository.findByCartIdAndProductId(cartId, productId))
                .thenReturn(null);
        when(corporatePricingResolver.resolvePrice(
                productId, new BigDecimal("45.50"), "USD"))
                .thenReturn(new BigDecimal("45.50"));
        when(cartMapper.toResponseDTO(cart)).thenReturn(mock(CartResponseDTO.class));
        when(productClient.reserveStockForCart(
                eq(productId), any(BigDecimal.class), eq(userId), eq(cartId)))
                .thenReturn(ResponseEntity.ok(inventory));

        cartService.addItemToCart(
                CartItemDTO.builder().productId(productId).quantity(1).build());

        assertThat(cart.getCartItems().get(0).getPrice()).isEqualTo(45.50);
    }

    @Test
    void quantityUpdateRecalculatesCorporatePrice() {
        Long userId = 101L;
        Long productId = 202L;
        Long cartId = 302L;

        ProductResponseDTO product = new ProductResponseDTO();
        product.setActive(true);

        InventoryResponseDTO inventory = new InventoryResponseDTO();
        inventory.setPrice(new BigDecimal("100.00"));
        inventory.setCurrency("USD");
        inventory.setAvailableQuantity(BigDecimal.TEN);

        CartItem item = CartItem.builder()
                .productId(productId)
                .quantity(1)
                .price(100.00)
                .build();

        Cart cart = Cart.builder()
                .id(cartId)
                .userId(userId)
                .status(CartStatus.ACTIVE)
                .cartItems(new ArrayList<>(List.of(item)))
                .build();

        when(currentUserService.getCurrentUserId()).thenReturn(userId);
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE))
                .thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdAndProductId(cartId, productId))
                .thenReturn(item);
        when(productClient.getProductById(productId))
                .thenReturn(ResponseEntity.ok(product));
        when(productClient.getInventoryByProductId(productId))
                .thenReturn(ResponseEntity.ok(inventory));
        when(corporatePricingResolver.resolvePrice(
                productId, new BigDecimal("100.00"), "USD"))
                .thenReturn(new BigDecimal("80.00"));
        when(cartMapper.toResponseDTO(cart)).thenReturn(mock(CartResponseDTO.class));
        when(productClient.updateReservedStockForCart(
                eq(productId), any(BigDecimal.class), any(BigDecimal.class),
                eq(userId), eq(cartId)))
                .thenReturn(ResponseEntity.ok(inventory));

        cartService.updateItemQuantity(productId, 2);

        assertThat(item.getQuantity()).isEqualTo(2);
        assertThat(item.getPrice()).isEqualTo(80.00);
        verify(corporatePricingResolver)
                .resolvePrice(productId, new BigDecimal("100.00"), "USD");
    }


    @Test
    void getCurrentUserOpenCart_shouldRefreshCorporatePriceWithoutChangingStock() {

        Long userId = 101L;
        Long productId = 200L;
        Long cartId = 300L;

        CartItem item = CartItem.builder()
                .productId(productId)
                .quantity(2)
                .price(80.00)
                .build();

        Cart cart = Cart.builder()
                .id(cartId)
                .userId(userId)
                .status(CartStatus.ACTIVE)
                .cartItems(new ArrayList<>(List.of(item)))
                .build();

        InventoryResponseDTO inventory = new InventoryResponseDTO();
        inventory.setPrice(new BigDecimal("100.00"));
        inventory.setCurrency("USD");

        CartResponseDTO responseDTO = mock(CartResponseDTO.class);

        when(currentUserService.getCurrentUserId())
                .thenReturn(userId);

        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE))
                .thenReturn(Optional.of(cart));

        when(productClient.getInventoryByProductId(productId))
                .thenReturn(ResponseEntity.ok(inventory));

        when(corporatePricingResolver.resolvePrice(
                productId,
                new BigDecimal("100.00"),
                "USD"
        )).thenReturn(new BigDecimal("70.00"));

        when(cartMapper.toResponseDTO(cart))
                .thenReturn(responseDTO);

        CartResponseDTO result = cartService.getCurrentUserOpenCart();

        assertThat(item.getPrice()).isEqualTo(70.00);
        assertThat(result).isSameAs(responseDTO);

        verify(cartItemRepository).save(item);

        verify(productClient, never()).reserveStockForCart(
                any(), any(), any(), any()
        );

        verify(productClient, never()).unreserveStockForCart(
                any(), any(), any(), any()
        );

        verify(productClient, never()).updateReservedStockForCart(
                any(), any(), any(), any(), any()
        );
    }


    @Test
    void pricingFailureMustNotReserveStockForNewItem() {
        Long userId = 101L;
        Long productId = 200L;
        Long cartId = 300L;

        ProductResponseDTO product = new ProductResponseDTO();
        product.setActive(true);

        InventoryResponseDTO inventory = new InventoryResponseDTO();
        inventory.setPrice(new BigDecimal("100.00"));
        inventory.setCurrency("USD");
        inventory.setAvailableQuantity(BigDecimal.TEN);

        Cart cart = Cart.builder()
                .id(cartId)
                .userId(userId)
                .status(CartStatus.ACTIVE)
                .cartItems(new ArrayList<>())
                .build();


        when(currentUserService.getCurrentUserId())
                .thenReturn(userId);

        when(cartRepository.findByUserIdAndStatus(
                userId, CartStatus.ACTIVE))
                .thenReturn(Optional.of(cart));

        when(productClient.getProductById(productId))
                .thenReturn(ResponseEntity.ok(product));

        when(productClient.getInventoryByProductId(productId))
                .thenReturn(ResponseEntity.ok(inventory));

        when(cartItemRepository.findByCartIdAndProductId(
                cartId, productId))
                .thenReturn(null);

        when(corporatePricingResolver.resolvePrice(
                productId, new BigDecimal("100.00"), "USD"))
                .thenThrow(new IllegalStateException(
                        "Corporate price currency mismatch"));

        assertThatThrownBy(() -> cartService.addItemToCart(
                        CartItemDTO.builder()
                                .productId(productId)
                                .quantity(2)
                                .build()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("currency mismatch");

        verify(productClient, never()).reserveStockForCart(
                any(), any(), any(), any());

        verify(productClient, never()).updateReservedStockForCart(
                any(), any(), any(), any(), any());

        verify(productClient, never()).unreserveStockForCart(
                any(), any(), any(), any());

        verify(cartItemRepository, never()).save(any());


        assertThat(cart.getCartItems()).isEmpty();

    }


    @Test
    void pricingFailureMustNotIncreaseExistingReservation() {
        Long userId = 101L;
        Long productId = 200L;
        Long cartId = 300L;

        ProductResponseDTO product = new ProductResponseDTO();
        product.setActive(true);

        InventoryResponseDTO inventory = new InventoryResponseDTO();
        inventory.setPrice(new BigDecimal("100.00"));
        inventory.setCurrency("USD");
        inventory.setAvailableQuantity(BigDecimal.TEN);

        Cart cart = Cart.builder()
                .id(cartId)
                .userId(userId)
                .status(CartStatus.ACTIVE)
                .cartItems(new ArrayList<>())
                .build();


        CartItem item = CartItem.builder()
                .productId(productId)
                .quantity(1)
                .price(100.00)
                .build();

        cart.getCartItems().add(item);

        when(currentUserService.getCurrentUserId())
                .thenReturn(userId);

        when(cartRepository.findByUserIdAndStatus(
                userId, CartStatus.ACTIVE))
                .thenReturn(Optional.of(cart));

        when(productClient.getProductById(productId))
                .thenReturn(ResponseEntity.ok(product));

        when(productClient.getInventoryByProductId(productId))
                .thenReturn(ResponseEntity.ok(inventory));

        when(cartItemRepository.findByCartIdAndProductId(
                cartId, productId))
                .thenReturn(item);

        when(corporatePricingResolver.resolvePrice(
                productId, new BigDecimal("100.00"), "USD"))
                .thenThrow(new IllegalStateException(
                        "Corporate price currency mismatch"));

        assertThatThrownBy(() -> cartService.addItemToCart(
                        CartItemDTO.builder()
                                .productId(productId)
                                .quantity(2)
                                .build()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("currency mismatch");

        verify(productClient, never()).reserveStockForCart(
                any(), any(), any(), any());

        verify(productClient, never()).updateReservedStockForCart(
                any(), any(), any(), any(), any());

        verify(productClient, never()).unreserveStockForCart(
                any(), any(), any(), any());

        verify(cartItemRepository, never()).save(any());


        assertThat(item.getQuantity()).isEqualTo(1);
        assertThat(item.getPrice()).isEqualTo(100.00);

    }


    @Test
    void pricingFailureMustNotChangeReservationOnQuantityUpdate() {
        Long userId = 101L;
        Long productId = 200L;
        Long cartId = 300L;

        ProductResponseDTO product = new ProductResponseDTO();
        product.setActive(true);

        InventoryResponseDTO inventory = new InventoryResponseDTO();
        inventory.setPrice(new BigDecimal("100.00"));
        inventory.setCurrency("USD");
        inventory.setAvailableQuantity(BigDecimal.TEN);

        Cart cart = Cart.builder()
                .id(cartId)
                .userId(userId)
                .status(CartStatus.ACTIVE)
                .cartItems(new ArrayList<>())
                .build();


        CartItem item = CartItem.builder()
                .productId(productId)
                .quantity(1)
                .price(100.00)
                .build();

        cart.getCartItems().add(item);

        when(currentUserService.getCurrentUserId())
                .thenReturn(userId);

        when(cartRepository.findByUserIdAndStatus(
                userId, CartStatus.ACTIVE))
                .thenReturn(Optional.of(cart));

        when(productClient.getProductById(productId))
                .thenReturn(ResponseEntity.ok(product));

        when(productClient.getInventoryByProductId(productId))
                .thenReturn(ResponseEntity.ok(inventory));

        when(cartItemRepository.findByCartIdAndProductId(
                cartId, productId))
                .thenReturn(item);

        when(corporatePricingResolver.resolvePrice(
                productId, new BigDecimal("100.00"), "USD"))
                .thenThrow(new IllegalStateException(
                        "Corporate price currency mismatch"));

        assertThatThrownBy(() -> cartService.updateItemQuantity(productId, 2))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("currency mismatch");

        verify(productClient, never()).reserveStockForCart(
                any(), any(), any(), any());

        verify(productClient, never()).updateReservedStockForCart(
                any(), any(), any(), any(), any());

        verify(productClient, never()).unreserveStockForCart(
                any(), any(), any(), any());

        verify(cartItemRepository, never()).save(any());


        assertThat(item.getQuantity()).isEqualTo(1);
        assertThat(item.getPrice()).isEqualTo(100.00);

    }

}
