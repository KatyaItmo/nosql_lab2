package com.fitness.nosql_lab1.dtos;

import com.fitness.nosql_lab1.objects.Product;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class ProductDto {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SaveRequest {
        private String name;
        private String description;
        private BigDecimal price;
        private List<String> tags;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Summary {
        private String id;
        private String name;
        private BigDecimal price;
        private List<String> tags;
        private String previewImageUrl;
        private boolean hasConflicts;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Details {
        private String id;
        private String name;
        private String description;
        private BigDecimal price;
        private List<String> tags;
        private Instant createdAt;
        private List<ImageInfo> images;
        private List<String> conflicts;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ImageInfo {
        private String filename;
        private String url;
        private String contentType;
        private Long sizeBytes;
    }

    public static Summary toSummary(Product product) {
        String previewUrl = null;
        if (product.getAttachments() != null && !product.getAttachments().isEmpty()) {
            String firstFile = product.getAttachments().keySet().iterator().next();
            previewUrl = buildAttachmentUrl(product.getId(), firstFile);
        }

        return Summary.builder()
                .id(product.getId())
                .name(product.getName())
                .price(product.getPrice())
                .tags(product.getTags() != null ? product.getTags() : List.of())
                .previewImageUrl(previewUrl)
                .hasConflicts(product.getConflicts() != null && !product.getConflicts().isEmpty())
                .build();
    }

    public static Details toDetails(Product product) {
        List<ImageInfo> imageList = List.of();
        if (product.getAttachments() != null && !product.getAttachments().isEmpty()) {
            imageList = product.getAttachments().entrySet().stream()
                    .map(entry -> ImageInfo.builder()
                            .filename(entry.getKey())
                            .url(buildAttachmentUrl(product.getId(), entry.getKey()))
                            .contentType(entry.getValue().getContentType())
                            .sizeBytes(entry.getValue().getLength())
                            .build())
                    .toList();
        }

        return Details.builder()
                .id(product.getId())
                .name(product.getName())
                .description(product.getDescription())
                .price(product.getPrice())
                .tags(product.getTags() != null ? product.getTags() : List.of())
                .createdAt(product.getCreatedAt())
                .images(imageList)
                .conflicts(product.getConflicts() != null ? product.getConflicts() : List.of())
                .build();
    }

    private static String buildAttachmentUrl(String productId, String filename) {
        return "/api/products/" + productId + "/attachments/" + filename;
    }
}
