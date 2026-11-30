package com.fitness.nosql_lab1.objects;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class Product {

    @JsonProperty("_id")
    private String id;

    @JsonProperty("_rev")
    private String rev;

    @Builder.Default
    private String type = "product";

    private String name;

    private String description;

    private BigDecimal price;

    private List<String> tags;

    @Builder.Default
    private Instant createdAt = Instant.now();

    @JsonProperty("_attachments")
    private Map<String, AttachmentMeta> attachments;

    @JsonProperty("_conflicts")
    private List<String> conflicts;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AttachmentMeta {

        @JsonProperty("content_type")
        private String contentType;

        private Integer revpos;

        private String digest;

        private Long length;

        private Boolean stub;
    }
}
