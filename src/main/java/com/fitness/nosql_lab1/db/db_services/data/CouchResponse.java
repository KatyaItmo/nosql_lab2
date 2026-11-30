package com.fitness.nosql_lab1.db.db_services.data;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.List;

public class CouchResponse {

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class DocActionResult {
        private boolean ok;
        private String id;
        private String rev;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class MangoFindResult<T> {
        private List<T> docs;
        private String warning;
    }
}
