package com.mankind.matrix_cart_service.service;

import com.mankind.api.product.dto.product.ProductResponseDTO;
import com.mankind.matrix_cart_service.client.ProductClient;
import com.mankind.matrix_product_service.service.CorporatePricingResolver;
import com.mankind.matrix_cart_service.dto.CartItemDTO;
import com.mankind.matrix_cart_service.dto.CartResponseDTO;
import com.mankind.matrix_cart_service.dto.CartItemResponseDTO;
import com.mankind.matrix_cart_service.mapper.CartItemMapper;
import com.mankind.matrix_cart_service.mapper.CartMapper;
import com.mankind.matrix_cart_service.model.Cart;
import com.mankind.matrix_cart_service.model.CartItem;
import com.mankind.matrix_cart_service.model.CartStatus;
import com.mankind.matrix_cart_service.repository.CartItemRepository;
import com.mankind.matrix_cart_service.repository.CartRepository;
import com.mankind.matrix_cart_service.exception.MaxQuantityPerPurchaseExceededException;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import feign.FeignException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CartService {

    private static final Logger log =
            LoggerFactory.getLogger(CartService.class);

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final CartMapper cartMapper;
    private final CartItemMapper cartItemMapper;
    private final CurrentUserService currentUserService;
    private final ProductClient productClient;
    private final CorporatePricingResolver corporatePricingResolver;

    // ============================================================
    // GET CURRENT USER CART
    // ============================================================

    @Transactional
    public CartResponseDTO getCurrentUserOpenCart() {

        Long userId = currentUserService.getCurrentUserId();

        Optional<Cart> cartOpt =
                cartRepository.findByUserIdAndStatus(
                        userId,
                        CartStatus.ACTIVE
                );

        if (cartOpt.isPresent()) {

            Cart cart = cartOpt.get();

            // Refresh prices before returning the cart.
            // This ensures checkout receives current corporate pricing.
            refreshCartPrices(cart);

            CartResponseDTO cartResponse =
                    cartMapper.toResponseDTO(cart);

            enrichCartItemsWithProductDetails(cartResponse);

            return cartResponse;
        }

        return null;
    }

    // ============================================================
    // REFRESH CORPORATE / REGULAR PRICES
    // ============================================================

    /**
     * Refreshes prices for all items in the active cart.
     *
     * Corporate customers receive their applicable corporate prices.
     * Other customers receive regular inventory prices.
     *
     * This method does not change stock reservations.
     */
    private void refreshCartPrices(Cart cart) {

        if (cart.getCartItems() == null
                || cart.getCartItems().isEmpty()) {
            return;
        }

        for (CartItem item : cart.getCartItems()) {

            Long productId = item.getProductId();

            // Retrieve inventory without checking or changing
            // existing reserved stock quantities.
            var inventoryResponse =
                    productClient.getInventoryByProductId(productId);

            if (inventoryResponse == null
                    || !inventoryResponse.getStatusCode().is2xxSuccessful()
                    || inventoryResponse.getBody() == null) {

                throw new IllegalStateException(
                        "Unable to retrieve inventory for product: "
                                + productId
                );
            }

            var inventory = inventoryResponse.getBody();

            // Validate the inventory price and currency.
            if (inventory.getPrice() == null
                    || inventory.getCurrency() == null
                    || inventory.getPrice().signum() < 0) {

                throw new IllegalStateException(
                        "Invalid price or currency for product: "
                                + productId
                );
            }

            // Resolve the latest corporate or regular price.
            BigDecimal latestPrice =
                    corporatePricingResolver.resolvePrice(
                            productId,
                            inventory.getPrice(),
                            inventory.getCurrency()
                    );

            if (latestPrice == null
                    || latestPrice.signum() < 0) {

                throw new IllegalStateException(
                        "Invalid resolved price for product: "
                                + productId
                );
            }

            double newPrice = latestPrice.doubleValue();

            if (!Double.isFinite(newPrice)) {
                throw new IllegalStateException(
                        "Non-finite resolved price for product: "
                                + productId
                );
            }

            // Save only when the price has changed.
            if (Double.compare(item.getPrice(), newPrice) != 0) {

                item.setPrice(newPrice);

                cartItemRepository.save(item);

                log.info(
                        "Refreshed price for product {} in cart {} to {}",
                        productId,
                        cart.getId(),
                        latestPrice
                );
            }
        }
    }

    // ============================================================
    // ENRICH CART ITEMS WITH PRODUCT DETAILS
    // ============================================================

    /**
     * Enriches cart items with product details
     * such as name, image, and description.
     */
    private void enrichCartItemsWithProductDetails(
            CartResponseDTO cartResponse) {

        if (cartResponse.getItems() != null) {

            double cartSubtotal = 0.0;

            for (CartItemResponseDTO item : cartResponse.getItems()) {

                try {

                    ResponseEntity<ProductResponseDTO> productResponse =
                            productClient.getProductById(
                                    item.getProductId()
                            );

                    if (productResponse.getStatusCode().is2xxSuccessful()
                            && productResponse.getBody() != null) {

                        ProductResponseDTO product =
                                productResponse.getBody();

                        item.setProductName(product.getName());

                        String productImage =
                                (product.getImages() != null
                                        && !product.getImages().isEmpty())
                                        ? product.getImages().get(0)
                                        : "";

                        item.setProductImage(productImage);

                        item.setProductDescription(
                                product.getDescription()
                        );
                    }

                } catch (Exception e) {

                    log.warn(
                            "Failed to fetch product details for productId: {}, error: {}",
                            item.getProductId(),
                            e.getMessage()
                    );

                    item.setProductName("Product not available");
                    item.setProductImage("");
                    item.setProductDescription("");
                }

                // Calculate subtotal for each cart item.
                double itemSubtotal =
                        item.getPrice() * item.getQuantity();

                item.setSubtotal(itemSubtotal);

                cartSubtotal += itemSubtotal;
            }

            calculateCartTotals(cartResponse, cartSubtotal);
        }
    }

    // ============================================================
    // CALCULATE CART TOTALS
    // ============================================================

    /**
     * Calculates cart subtotal, tax, and total.
     */
    private void calculateCartTotals(
            CartResponseDTO cartResponse,
            double subtotal) {

        final double TAX_RATE = 0.10;

        cartResponse.setSubtotal(subtotal);

        double tax = subtotal * TAX_RATE;

        double total = subtotal + tax;

        cartResponse.setTax(tax);
        cartResponse.setTotal(total);
    }

    // ============================================================
    // PRODUCT VALIDATION
    // ============================================================

    private ProductResponseDTO validateProductActive(
            Long productId) {

        ResponseEntity<ProductResponseDTO> productResponse =
                productClient.getProductById(productId);

        if (!productResponse.getStatusCode().is2xxSuccessful()
                || productResponse.getBody() == null) {

            throw new EntityNotFoundException(
                    "Product not found"
            );
        }

        ProductResponseDTO product =
                productResponse.getBody();

        if (!product.isActive()) {

            throw new IllegalStateException(
                    "Product is not active"
            );
        }

        return product;
    }

    // ============================================================
    // INVENTORY AND STOCK VALIDATION
    // ============================================================

    private com.mankind.api.product.dto.inventory.InventoryResponseDTO
    validateInventoryAndStock(
            Long productId,
            int requestedQuantity) {

        ResponseEntity<
                com.mankind.api.product.dto.inventory.InventoryResponseDTO
                > inventoryResponse =
                productClient.getInventoryByProductId(productId);

        if (!inventoryResponse.getStatusCode().is2xxSuccessful()
                || inventoryResponse.getBody() == null) {

            throw new EntityNotFoundException(
                    "Product inventory not found"
            );
        }

        var inventory = inventoryResponse.getBody();

        if (inventory.getAvailableQuantity() == null
                || requestedQuantity >
                inventory.getAvailableQuantity().intValue()) {

            throw new IllegalStateException(
                    "Not enough stock available"
            );
        }

        return inventory;
    }

    // ============================================================
    // MAXIMUM QUANTITY VALIDATION
    // ============================================================

    private void validateMaxQuantity(
            com.mankind.api.product.dto.inventory.InventoryResponseDTO inventory,
            int quantity) {

        if (inventory.getMaxQuantityPerPurchase() != null
                && quantity >
                inventory.getMaxQuantityPerPurchase().intValue()) {

            throw new MaxQuantityPerPurchaseExceededException(
                    "Quantity " + quantity
                            + " exceeds the maximum allowed per purchase ("
                            + inventory.getMaxQuantityPerPurchase().intValue()
                            + ") for this product."
            );
        }
    }

    // ============================================================
    // ADD ITEM TO CART
    // ============================================================

    @Transactional
    public CartResponseDTO addItemToCart(CartItemDTO itemDTO) {

        Long userId = currentUserService.getCurrentUserId();

        // Validate that the product is active.
        validateProductActive(itemDTO.getProductId());

        // Get existing cart or create a new one.
        Cart cart =
                cartRepository.findByUserIdAndStatus(
                        userId,
                        CartStatus.ACTIVE
                ).orElse(null);

        if (cart == null) {

            cart = Cart.builder()
                    .userId(userId)
                    .status(CartStatus.ACTIVE)
                    .cartItems(new java.util.ArrayList<>())
                    .build();

            cart = cartRepository.save(cart);
        }

        try {

            // Validate inventory and requested quantity.
            var inventory =
                    validateInventoryAndStock(
                            itemDTO.getProductId(),
                            itemDTO.getQuantity()
                    );

            validateMaxQuantity(
                    inventory,
                    itemDTO.getQuantity()
            );

            CartItem cartItem =
                    cartItemRepository.findByCartIdAndProductId(
                            cart.getId(),
                            itemDTO.getProductId()
                    );

            double resolvedPrice = resolveValidatedPrice(
                    itemDTO.getProductId(),
                    inventory.getPrice(),
                    inventory.getCurrency()
            );

            if (cartItem != null) {

                // Update existing cart item.
                int newQuantity =
                        cartItem.getQuantity()
                                + itemDTO.getQuantity();

                validateMaxQuantity(inventory, newQuantity);

                if (inventory.getAvailableQuantity() != null
                        && newQuantity >
                        inventory.getAvailableQuantity().intValue()) {

                    throw new IllegalStateException(
                            "Not enough stock available for the requested quantity"
                    );
                }

                int oldQuantity = cartItem.getQuantity();

                // Update reserved stock.
                productClient.updateReservedStockForCart(
                        itemDTO.getProductId(),
                        BigDecimal.valueOf(oldQuantity),
                        BigDecimal.valueOf(newQuantity),
                        userId,
                        cart.getId()
                );

                cartItem.setQuantity(newQuantity);

                cartItem.setPrice(resolvedPrice);

                cartItemRepository.save(cartItem);

            } else {

                // Reserve inventory for new cart item.
                productClient.reserveStockForCart(
                        itemDTO.getProductId(),
                        BigDecimal.valueOf(
                                itemDTO.getQuantity()
                        ),
                        userId,
                        cart.getId()
                );



                cartItem = CartItem.builder()
                        .cart(cart)
                        .productId(itemDTO.getProductId())
                        .quantity(itemDTO.getQuantity())
                        .price(resolvedPrice)
                        .build();

                cart.getCartItems().add(cartItem);

                cartItemRepository.save(cartItem);
            }

            // Update cart status.
            if (cart.getCartItems() == null
                    || cart.getCartItems().isEmpty()) {

                cart.setStatus(CartStatus.REMOVED);

            } else {

                cart.setStatus(CartStatus.ACTIVE);
            }

            cartRepository.save(cart);

            CartResponseDTO cartResponse =
                    cartMapper.toResponseDTO(cart);

            enrichCartItemsWithProductDetails(cartResponse);

            return cartResponse;

        } catch (FeignException e) {

            log.error(
                    "Feign error when calling product-service: status={}, content={}",
                    e.status(),
                    e.contentUTF8()
            );

            throw e;

        } catch (ResponseStatusException e) {

            log.error(
                    "ResponseStatusException: status={}, reason={}",
                    e.getStatusCode(),
                    e.getReason()
            );

            throw e;
        }
    }

    // ============================================================
    // UPDATE ITEM QUANTITY
    // ============================================================

    @Transactional
    public CartResponseDTO updateItemQuantity(
            Long productId,
            int quantity) {

        Long userId = currentUserService.getCurrentUserId();

        Cart cart =
                cartRepository.findByUserIdAndStatus(
                        userId,
                        CartStatus.ACTIVE
                ).orElseThrow(
                        () -> new EntityNotFoundException(
                                "Active cart not found"
                        )
                );

        CartItem cartItem =
                cartItemRepository.findByCartIdAndProductId(
                        cart.getId(),
                        productId
                );

        if (cartItem == null) {

            throw new EntityNotFoundException(
                    "Cart item not found"
            );
        }

        try {

            // Validate product and inventory.
            validateProductActive(productId);

            var inventory =
                    validateInventoryAndStock(
                            productId,
                            quantity
                    );

            validateMaxQuantity(inventory, quantity);

            int oldQuantity = cartItem.getQuantity();

            if (quantity <= 0) {

                // Remove item and release reserved stock.
                productClient.unreserveStockForCart(
                        productId,
                        BigDecimal.valueOf(oldQuantity),
                        userId,
                        cart.getId()
                );

                cart.getCartItems().remove(cartItem);

                cartItemRepository.delete(cartItem);

            } else {

                double resolvedPrice = resolveValidatedPrice(
                        productId,
                        inventory.getPrice(),
                        inventory.getCurrency()
                );

                // Update reserved stock.
                productClient.updateReservedStockForCart(
                        productId,
                        BigDecimal.valueOf(oldQuantity),
                        BigDecimal.valueOf(quantity),
                        userId,
                        cart.getId()
                );

                cartItem.setQuantity(quantity);

                cartItem.setPrice(resolvedPrice);

                cartItemRepository.save(cartItem);
            }

            // Close cart if empty.
            if (cart.getCartItems().isEmpty()) {

                cart.setStatus(CartStatus.REMOVED);

            } else {

                cart.setStatus(CartStatus.ACTIVE);
            }

            cartRepository.save(cart);

            CartResponseDTO cartResponse =
                    cartMapper.toResponseDTO(cart);

            enrichCartItemsWithProductDetails(cartResponse);

            return cartResponse;

        } catch (FeignException e) {

            log.error(
                    "Feign error when calling product-service: status={}, content={}",
                    e.status(),
                    e.contentUTF8()
            );

            throw e;

        } catch (ResponseStatusException e) {

            log.error(
                    "ResponseStatusException: status={}, reason={}",
                    e.getStatusCode(),
                    e.getReason()
            );

            throw e;
        }
    }

    // ============================================================
    // REMOVE ITEM FROM CART
    // ============================================================

    @Transactional
    public CartResponseDTO removeItemFromCart(
            Long productId) {

        return updateItemQuantity(productId, 0);
    }

    // ============================================================
    // MARK CART AS CONVERTED
    // ============================================================

    /**
     * Marks the current user's cart as CONVERTED.
     * Used by the order service when an order is created.
     */
    @Transactional
    public CartResponseDTO markCartAsConverted(
            Long orderId) {

        Long userId = currentUserService.getCurrentUserId();

        Optional<Cart> cartOpt =
                cartRepository.findByUserIdAndStatus(
                        userId,
                        CartStatus.ACTIVE
                );

        if (cartOpt.isEmpty()) {

            throw new EntityNotFoundException(
                    "No active cart found for user"
            );
        }

        Cart cart = cartOpt.get();

        cart.setStatus(CartStatus.CONVERTED);

        Cart savedCart = cartRepository.save(cart);

        log.info(
                "Cart {} converted to CONVERTED status for order: {}",
                cart.getId(),
                orderId
        );

        // Convert reserved inventory to sold.
        for (CartItem cartItem : cart.getCartItems()) {

            try {

                productClient.convertReservedToSold(
                        cartItem.getProductId(),
                        BigDecimal.valueOf(
                                cartItem.getQuantity()
                        ),
                        orderId
                );

                log.info(
                        "Converted {} units of product {} from reserved to sold for order: {}",
                        cartItem.getQuantity(),
                        cartItem.getProductId(),
                        orderId
                );

            } catch (Exception e) {

                log.error(
                        "Failed to convert inventory for product {}: {}",
                        cartItem.getProductId(),
                        e.getMessage()
                );

                // Preserve existing behavior:
                // log the failure without stopping cart conversion.
            }
        }

        return cartMapper.toResponseDTO(savedCart);
    }
    private double resolveValidatedPrice(
            Long productId,
            BigDecimal regularPrice,
            String currency) {

        if (regularPrice == null
                || regularPrice.signum() < 0
                || currency == null
                || currency.isBlank()) {
            throw new IllegalStateException(
                    "Invalid inventory price or currency"
            );
        }

        BigDecimal resolvedPrice =
                corporatePricingResolver.resolvePrice(
                        productId, regularPrice, currency
                );

        if (resolvedPrice == null
                || resolvedPrice.signum() < 0
                || !Double.isFinite(resolvedPrice.doubleValue())) {
            throw new IllegalStateException(
                    "Invalid resolved price"
            );
        }

        return resolvedPrice.doubleValue();
    }

}
