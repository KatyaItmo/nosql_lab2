package com.fitness.nosql_lab1.db.repos;

import com.fitness.nosql_lab1.db.db_services.CouchDbService;
import com.fitness.nosql_lab1.db.db_services.data.CouchResponse;
import com.fitness.nosql_lab1.objects.order.Order;
import jakarta.annotation.PostConstruct;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;

import java.util.*;

@Slf4j
@Repository
@RequiredArgsConstructor
public class OrderDao {

    private static final String ID_PREFIX = "order:";
    private static final String MODERATOR_INDEX = "idx-orders-by-status-and-date";
    private static final String USER_INDEX = "idx-orders-by-userid-status-date";
    private static final String DESIGN_DOC = "orders";
    private static final String VALIDATION_DESIGN_DOC = "_design/validation";
    private static final String STATUS_STATS_VIEW = "status_changes_stats";

    private final CouchDbService couchDbService;

    @PostConstruct
    public void initMigrationValidationAndIndexes() {
        try {
            migrateLegacyOrders();

            initValidationDesignDoc();

            couchDbService.createIndex(Map.of(
                    "index", Map.of("fields", List.of("type", "status", "createdAt")),
                    "name", MODERATOR_INDEX,
                    "type", "json"
            ), 1);

            couchDbService.createIndex(Map.of(
                    "index", Map.of("fields", List.of("type", "userId", "status", "createdAt")),
                    "name", USER_INDEX,
                    "type", "json"
            ), 1);

            initAnalyticsDesignDoc();

            log.info("миграция заказов, validate_doc_update и индексы успешно применены");
        } catch (Exception e) {
            log.warn("ошибка при инициализации OrderDao: {}", e.getMessage());
        }
    }

    public void migrateLegacyOrders() {
        Map<String, Object> query = Map.of(
                "selector", Map.of(
                        "type", "order",
                        "user", Map.of("$exists", true)
                ),
                "limit", 1000
        );

        List<Order> legacyOrders = couchDbService.find(query, Order.class, 1);
        int migratedCount = 0;

        for (Order order : legacyOrders) {
            if (order.getUser() != null) {
                if (order.getUserId() == null) {
                    order.setUserId(order.getUser().getId());
                }
                order.setUser(null);
                CouchResponse.DocActionResult res = couchDbService.save(order.getId(), order, 1);
                order.setRev(res.getRev());
                migratedCount++;
            }
        }

        if (migratedCount > 0) {
            log.info("успешно мигрировано старых заказов на ссылку userId: {}", migratedCount);
        }
    }

    private void initValidationDesignDoc() {
        Optional<Map> existing = couchDbService.findById(VALIDATION_DESIGN_DOC, Map.class, false, 1);

        Map<String, Object> designDoc = new LinkedHashMap<>();
        designDoc.put("_id", VALIDATION_DESIGN_DOC);
        existing.ifPresent(doc -> designDoc.put("_rev", doc.get("_rev")));
        designDoc.put("language", "javascript");

        String validateFn = """
                function(newDoc, oldDoc, userCtx) {
                  if (newDoc._deleted) return;
                  if (!newDoc.type) {
                    throw({ forbidden: 'документ обязан содержать поле type' });
                  }
                  if (newDoc.type === 'order') {
                    if (newDoc.user) {
                      throw({ forbidden: 'запрещена устаревшая схема: используйте ссылку userId вместо вложенного объекта user' });
                    }
                    if (!newDoc.userId || typeof newDoc.userId !== 'string' || newDoc.userId.indexOf('user:') !== 0) {
                      throw({ forbidden: 'заказ обязан содержать корректную ссылку userId (формата user:<username>)' });
                    }
                  }
                }
                """;

        designDoc.put("validate_doc_update", validateFn);
        couchDbService.save(VALIDATION_DESIGN_DOC, designDoc, 1);
    }

    private void initAnalyticsDesignDoc() {
        String designDocId = "_design/" + DESIGN_DOC;
        Optional<Map> existing = couchDbService.findById(designDocId, Map.class, false, 1);

        Map<String, Object> designDoc = new LinkedHashMap<>();
        designDoc.put("_id", designDocId);
        existing.ifPresent(doc -> designDoc.put("_rev", doc.get("_rev")));
        designDoc.put("language", "javascript");

        Map<String, Object> viewDef = Map.of(
                "map", "function(doc) { if (doc.type === 'order' && doc.statusChangeCount !== undefined) { emit(null, doc.statusChangeCount); } }",
                "reduce", "_stats"
        );
        designDoc.put("views", Map.of(STATUS_STATS_VIEW, viewDef));

        couchDbService.save(designDocId, designDoc, 1);
    }

    public String buildId(String rawId) {
        return rawId.startsWith(ID_PREFIX) ? rawId : ID_PREFIX + rawId;
    }

    public Order create(Order order, int node) {
        if (order.getId() == null) {
            order.setId(ID_PREFIX + UUID.randomUUID());
        } else {
            order.setId(buildId(order.getId()));
        }
        order.setStatus(Order.Status.NEW);
        order.setStatusChangeCount(0);

        CouchResponse.DocActionResult result = couchDbService.save(order.getId(), order, node);
        order.setRev(result.getRev());
        return order;
    }

    public Optional<Order> findById(String id, boolean includeConflicts, int node) {
        return couchDbService.findById(buildId(id), Order.class, includeConflicts, node);
    }

    public Order updateStatus(Order order, Order.Status newStatus, int node) {
        if (order.getStatus() != newStatus) {
            order.setStatus(newStatus);
            int currentCount = (order.getStatusChangeCount() == null) ? 0 : order.getStatusChangeCount();
            order.setStatusChangeCount(currentCount + 1);
        }

        CouchResponse.DocActionResult result = couchDbService.save(order.getId(), order, node);
        order.setRev(result.getRev());
        return order;
    }

    public List<Order> findAllForModerator(Order.Status status, int limit, int skip, int node) {
        Map<String, Object> selector = new LinkedHashMap<>();
        selector.put("type", "order");
        if (status != null) {
            selector.put("status", status.name());
        } else {
            selector.put("status", Collections.singletonMap("$gt", null));
        }
        selector.put("createdAt", Collections.singletonMap("$gt", null));

        Map<String, Object> mangoQuery = new LinkedHashMap<>();
        mangoQuery.put("selector", selector);
        mangoQuery.put("sort", List.of(
                Map.of("type", "desc"),
                Map.of("status", "desc"),
                Map.of("createdAt", "desc")
        ));
        mangoQuery.put("use_index", MODERATOR_INDEX);
        mangoQuery.put("limit", limit);
        mangoQuery.put("skip", skip);

        return couchDbService.find(mangoQuery, Order.class, node);
    }

    public List<Order> findAllForUser(String userId, Order.Status status, int limit, int skip, int node) {
        String fullUserId = userId.startsWith("user:") ? userId : "user:" + userId;

        Map<String, Object> selector = new LinkedHashMap<>();
        selector.put("type", "order");
        selector.put("userId", fullUserId); // Теперь фильтруем по плоской ссылке userId!
        if (status != null) {
            selector.put("status", status.name());
        } else {
            selector.put("status", Collections.singletonMap("$gt", null));
        }
        selector.put("createdAt", Collections.singletonMap("$gt", null));

        Map<String, Object> mangoQuery = new LinkedHashMap<>();
        mangoQuery.put("selector", selector);
        mangoQuery.put("sort", List.of(
                Map.of("type", "desc"),
                Map.of("userId", "desc"),
                Map.of("status", "desc"),
                Map.of("createdAt", "desc")
        ));
        mangoQuery.put("use_index", USER_INDEX);
        mangoQuery.put("limit", limit);
        mangoQuery.put("skip", skip);

        return couchDbService.find(mangoQuery, Order.class, node);
    }

    public StatusAnalytics getStatusChangeAnalytics(int node) {
        JsonNode response = couchDbService.queryView(DESIGN_DOC, STATUS_STATS_VIEW, true, node);
        JsonNode rows = response.path("rows");

        if (rows.isEmpty()) {
            return new StatusAnalytics(0L, 0.0, 0, 0);
        }

        JsonNode stats = rows.get(0).path("value");
        long count = stats.path("count").asLong(0);
        double sum = stats.path("sum").asDouble(0.0);
        int min = stats.path("min").asInt(0);
        int max = stats.path("max").asInt(0);
        double avg = (count > 0) ? (sum / count) : 0.0;

        return new StatusAnalytics(count, avg, min, max);
    }

    public Order resolveConflicts(String id, int node) {
        String docId = buildId(id);
        Order current = couchDbService.findById(docId, Order.class, true, node)
                .orElseThrow(() -> new RuntimeException("заказ не найден: " + docId));

        List<String> conflictRevs = current.getConflicts();
        if (conflictRevs == null || conflictRevs.isEmpty()) {
            return current;
        }

        for (String conflictRev : conflictRevs) {
            couchDbService.findByIdAndRev(docId, conflictRev, Order.class, node)
                    .ifPresent(loser -> {
                        int currChanges = current.getStatusChangeCount() != null ? current.getStatusChangeCount() : 0;
                        int loserChanges = loser.getStatusChangeCount() != null ? loser.getStatusChangeCount() : 0;
                        if (loserChanges > currChanges) {
                            current.setStatus(loser.getStatus());
                            current.setStatusChangeCount(loserChanges);
                        }
                    });
        }

        current.setConflicts(null);
        CouchResponse.DocActionResult saved = couchDbService.save(docId, current, node);
        current.setRev(saved.getRev());

        for (String conflictRev : conflictRevs) {
            couchDbService.delete(docId, conflictRev, node);
        }

        return current;
    }

    @Data
    @AllArgsConstructor
    public static class StatusAnalytics {
        private long totalOrders;
        private double averageStatusChanges;
        private int minStatusChanges;
        private int maxStatusChanges;
    }
}