package com.fitness.nosql_lab1.dtos;

import com.fitness.nosql_lab1.objects.order.Order;
import com.fitness.nosql_lab1.objects.order.OrderItem;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class OrderDto {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateResponse {
        private Details order;
        private String confirmationCode;
        private long expiresInSeconds;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Summary {
        private String id;
        private String customerUsername;
        private Order.Status status;
        private int itemsCount;
        private BigDecimal totalPrice;
        private Instant createdAt;
        private boolean hasConflicts;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Details {
        private String id;
        private String customerUsername;
        private Order.Status status;
        private int statusChangeCount;
        private List<ItemInfo> items;
        private BigDecimal totalPrice;
        private Instant createdAt;
        private List<String> conflicts;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemInfo {
        private String productId;
        private String productName;
        private BigDecimal price;
        private Integer quantity;
        private BigDecimal subtotal;
    }

    public static Summary toSummary(Order order) {
        int count = (order.getItems() != null) ? order.getItems().size() : 0;
        return Summary.builder()
                .id(order.getId())
                .customerUsername(extractUsername(order))
                .status(order.getStatus())
                .itemsCount(count)
                .totalPrice(order.getTotalPrice())
                .createdAt(order.getCreatedAt())
                .hasConflicts(order.getConflicts() != null && !order.getConflicts().isEmpty())
                .build();
    }

    public static Details toDetails(Order order) {
        List<ItemInfo> itemInfos = List.of();
        if (order.getItems() != null) {
            itemInfos = order.getItems().stream()
                    .map(OrderDto::toItemInfo)
                    .toList();
        }

        return Details.builder()
                .id(order.getId())
                .customerUsername(extractUsername(order))
                .status(order.getStatus())
                .statusChangeCount(order.getStatusChangeCount() != null ? order.getStatusChangeCount() : 0)
                .items(itemInfos)
                .totalPrice(order.getTotalPrice())
                .createdAt(order.getCreatedAt())
                .conflicts(order.getConflicts() != null ? order.getConflicts() : List.of())
                .build();
    }

    private static ItemInfo toItemInfo(OrderItem item) {
        return ItemInfo.builder()
                .productId(item.getProduct() != null ? item.getProduct().getId() : null)
                .productName(item.getProduct() != null ? item.getProduct().getName() : null)
                .price(item.getProduct() != null ? item.getProduct().getPrice() : null)
                .quantity(item.getQuantity())
                .subtotal(item.getSubtotal())
                .build();
    }

    private static String extractUsername(Order order) {
        if (order.getUser() != null && order.getUser().getUsername() != null) {
            return order.getUser().getUsername();
        }
        if (order.getUserId() != null) {
            return order.getUserId().replaceFirst("^user:", "");
        }
        return "unknown";
    }
}