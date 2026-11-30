package com.fitness.nosql_lab1.objects.order;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fitness.nosql_lab1.objects.user.UserData;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class Order {

    @JsonProperty("_id")
    private String id;

    @JsonProperty("_rev")
    private String rev;

    @Builder.Default
    private String type = "order";

    private UserData user;

    private String userId;

    @Builder.Default
    private Status status = Status.NEW;

    @Builder.Default
    private Integer statusChangeCount = 0;

    private List<OrderItem> items;

    private BigDecimal totalPrice;

    @Builder.Default
    private Instant createdAt = Instant.now();

    @JsonProperty("_conflicts")
    private List<String> conflicts;

    public enum Status {
        NEW,
        CONFIRMED,
        DELETED,
        ACCEPTED,
        REJECTED
    }
}
