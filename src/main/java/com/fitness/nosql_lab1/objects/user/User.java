package com.fitness.nosql_lab1.objects.user;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class User {

    @JsonProperty("_id")
    private String id;

    @JsonProperty("_rev")
    private String rev;

    @Builder.Default
    private String type = "user";

    private String username;

    private String passwordHash;

    private Role role;

    @Builder.Default
    private Instant createdAt = Instant.now();

    @JsonProperty("_conflicts")
    private List<String> conflicts;
}
