package com.fitness.nosql_lab1.db.repos;

import com.fitness.nosql_lab1.db.db_services.CouchDbService;
import com.fitness.nosql_lab1.db.db_services.data.CouchResponse;
import com.fitness.nosql_lab1.objects.Product;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Repository;

import java.util.*;

@Slf4j
@Repository
@RequiredArgsConstructor
public class ProductDao {

    private static final String ID_PREFIX = "product:";
    private static final String INDEX_NAME = "idx-products-by-type-and-name";

    private final CouchDbService couchDbService;

    @PostConstruct
    public void initIndex() {
        try {
            Map<String, Object> indexDef = Map.of(
                    "index", Map.of("fields", List.of("type", "name")),
                    "name", INDEX_NAME,
                    "type", "json"
            );
            couchDbService.createIndex(indexDef, 1);
            log.info("Mango-индекс '{}' успешно инициализирован", INDEX_NAME);
        } catch (Exception e) {
            log.warn("не удалось создать индекс '{}' при старте: {}", INDEX_NAME, e.getMessage());
        }
    }

    public String buildId(String rawId) {
        return rawId.startsWith(ID_PREFIX) ? rawId : ID_PREFIX + rawId;
    }

    public Product save(Product product, int node) {
        if (product.getId() == null) {
            product.setId(ID_PREFIX + UUID.randomUUID());
        } else {
            product.setId(buildId(product.getId()));
        }

        CouchResponse.DocActionResult result = couchDbService.save(product.getId(), product, node);
        product.setRev(result.getRev());
        return product;
    }

    public Optional<Product> findById(String id, boolean includeConflicts, int node) {
        return couchDbService.findById(buildId(id), Product.class, includeConflicts, node);
    }

    public List<Product> findAllPaged(String tag, int limit, int skip, int node) {
        Map<String, Object> selector = new LinkedHashMap<>();
        selector.put("type", "product");
        selector.put("name", Collections.singletonMap("$gt", null));

        if (tag != null && !tag.isBlank()) {
            selector.put("tags", Map.of("$elemMatch", Map.of("$eq", tag.trim())));
        }

        Map<String, Object> mangoQuery = new LinkedHashMap<>();
        mangoQuery.put("selector", selector);
        mangoQuery.put("sort", List.of(
                Map.of("type", "asc"),
                Map.of("name", "asc")
        ));
        mangoQuery.put("use_index", INDEX_NAME);
        mangoQuery.put("limit", limit);
        mangoQuery.put("skip", skip);

        return couchDbService.find(mangoQuery, Product.class, node);
    }

    public String addAttachment(String id, String rev, String filename, byte[] bytes, String contentType, int node) {
        CouchResponse.DocActionResult result = couchDbService.putAttachment(
                buildId(id), rev, filename, bytes, contentType, node
        );
        return result.getRev();
    }

    public void removeAttachment(String id, String rev, String filename, int node) {
        couchDbService.deleteAttachment(buildId(id), rev, filename, node);
    }

    public ResponseEntity<byte[]> getAttachment(String id, String filename, int node) {
        return couchDbService.getAttachment(buildId(id), filename, node);
    }

    public void delete(String id, String rev, int node) {
        couchDbService.delete(buildId(id), rev, node);
    }

    public Product resolveConflicts(String id, int node) {
        String docId = buildId(id);
        Product current = couchDbService.findById(docId, Product.class, true, node)
                .orElseThrow(() -> new RuntimeException("товар не найден: " + docId));

        List<String> conflictRevs = current.getConflicts();
        if (conflictRevs == null || conflictRevs.isEmpty()) {
            return current;
        }

        Set<String> mergedTags = new LinkedHashSet<>();
        if (current.getTags() != null) {
            mergedTags.addAll(current.getTags());
        }

        for (String conflictRev : conflictRevs) {
            couchDbService.findByIdAndRev(docId, conflictRev, Product.class, node)
                    .ifPresent(loser -> {
                        if (loser.getTags() != null) {
                            mergedTags.addAll(loser.getTags());
                        }
                    });
        }

        current.setTags(new ArrayList<>(mergedTags));
        current.setConflicts(null);

        CouchResponse.DocActionResult saved = couchDbService.save(docId, current, node);
        current.setRev(saved.getRev());

        for (String conflictRev : conflictRevs) {
            couchDbService.delete(docId, conflictRev, node);
        }

        return current;
    }
}
