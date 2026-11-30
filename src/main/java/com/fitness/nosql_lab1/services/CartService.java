package com.fitness.nosql_lab1.services;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.fitness.nosql_lab1.db.repos.ProductDao;
import com.fitness.nosql_lab1.db.db_services.EtcdService;
import com.fitness.nosql_lab1.dtos.CartDto;
import com.fitness.nosql_lab1.objects.Product;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CartService {

    private static final String CART_PREFIX = "cart:";
    private static final long CART_TTL_SECONDS = 1984;

    private final EtcdService etcdService;
    private final ProductDao productDao;
    private final ObjectMapper objectMapper;

    private String buildKey(String username) {
        return CART_PREFIX + username;
    }

    public CartDto.CartResponse getCart(String username, int node) {
        List<CartDto.CartItem> rawItems = loadItemsFromEtcd(username);
        if (rawItems.isEmpty()) {
            return CartDto.CartResponse.builder()
                    .items(List.of())
                    .totalPrice(BigDecimal.ZERO)
                    .removedNotices(List.of())
                    .build();
        }

        List<CartDto.CartItem> validItems = new ArrayList<>();
        List<String> removedNotices = new ArrayList<>();
        boolean wasModified = false;

        for (CartDto.CartItem item : rawItems) {
            CartDto.ProductSnapshot snap = item.getProduct();
            Optional<Product> actualOpt = productDao.findById(snap.getId(), false, node);

            if (actualOpt.isEmpty()) {
                removedNotices.add("товар '" + snap.getName() + "' больше не доступен и был удален из корзины");
                wasModified = true;
                continue;
            }

            Product actual = actualOpt.get();
            if (!isSnapshotUpToDate(snap, actual)) {
                removedNotices.add("параметры или цена товара '" + actual.getName() + "' изменились, позиция удалена из корзины");
                wasModified = true;
                continue;
            }

            validItems.add(item);
        }

        if (wasModified) {
            saveItemsToEtcd(username, validItems);
        }

        return buildResponse(validItems, removedNotices);
    }

    public CartDto.CartResponse addItem(String username, String productId, int quantity, int node) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("количество товара должно быть больше нуля");
        }

        Product actualProduct = productDao.findById(productId, false, node)
                .orElseThrow(() -> new RuntimeException("товар не найден: " + productId));

        CartDto.CartResponse currentCart = getCart(username, node);
        List<CartDto.CartItem> items = new ArrayList<>(currentCart.getItems());

        Optional<CartDto.CartItem> existingOpt = items.stream()
                .filter(i -> i.getProduct().getId().equals(actualProduct.getId()))
                .findFirst();

        if (existingOpt.isPresent()) {
            CartDto.CartItem existing = existingOpt.get();
            int newQty = existing.getQuantity() + quantity;
            existing.setQuantity(newQty);
            existing.setSubtotal(actualProduct.getPrice().multiply(BigDecimal.valueOf(newQty)));
        } else {
            CartDto.ProductSnapshot snapshot = CartDto.ProductSnapshot.builder()
                    .id(actualProduct.getId())
                    .name(actualProduct.getName())
                    .description(actualProduct.getDescription())
                    .price(actualProduct.getPrice())
                    .build();

            BigDecimal subtotal = actualProduct.getPrice().multiply(BigDecimal.valueOf(quantity));
            items.add(CartDto.CartItem.builder()
                    .product(snapshot)
                    .quantity(quantity)
                    .subtotal(subtotal)
                    .build());
        }

        saveItemsToEtcd(username, items);
        return buildResponse(items, currentCart.getRemovedNotices());
    }

    public CartDto.CartResponse removeItem(String username, String productId, int node) {
        String fullProductId = productDao.buildId(productId);
        List<CartDto.CartItem> items = new ArrayList<>(loadItemsFromEtcd(username));

        items.removeIf(item -> item.getProduct().getId().equals(fullProductId));

        saveItemsToEtcd(username, items);
        return getCart(username, node);
    }

    public void clearCart(String username) {
        etcdService.delete(buildKey(username));
    }

    private boolean isSnapshotUpToDate(CartDto.ProductSnapshot snap, Product actual) {
        boolean samePrice = snap.getPrice() != null && actual.getPrice() != null
                && snap.getPrice().compareTo(actual.getPrice()) == 0;
        boolean sameName = Objects.equals(snap.getName(), actual.getName());
        boolean sameDesc = Objects.equals(snap.getDescription(), actual.getDescription());

        return samePrice && sameName && sameDesc;
    }

    private List<CartDto.CartItem> loadItemsFromEtcd(String username) {
        String json = etcdService.get(buildKey(username));
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<CartDto.CartItem>>() {});
        } catch (Exception e) {
            log.error("ошибка десериализации корзины для {}: {}", username, e.getMessage());
            return new ArrayList<>();
        }
    }

    private void saveItemsToEtcd(String username, List<CartDto.CartItem> items) {
        String key = buildKey(username);
        if (items.isEmpty()) {
            etcdService.delete(key);
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(items);
            etcdService.putTemporary(key, json, CART_TTL_SECONDS);
        } catch (Exception e) {
            throw new RuntimeException("не удалось сохранить корзину в etcd", e);
        }
    }

    private CartDto.CartResponse buildResponse(List<CartDto.CartItem> items, List<String> notices) {
        BigDecimal total = items.stream()
                .map(CartDto.CartItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return CartDto.CartResponse.builder()
                .items(items)
                .totalPrice(total)
                .removedNotices(notices != null ? notices : List.of())
                .build();
    }
}
