package com.fitness.nosql_lab1.services;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.fitness.nosql_lab1.db.repos.ProductDao;
import com.fitness.nosql_lab1.db.db_services.EtcdService;
import com.fitness.nosql_lab1.dtos.PagedResponse;
import com.fitness.nosql_lab1.dtos.ProductDto;
import com.fitness.nosql_lab1.objects.Product;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {
    private final SimpMessagingTemplate messagingTemplate;

    private static final String CACHE_PREFIX = "products:cache:";
    private static final long CACHE_TTL_SECONDS = 300;

    private final ProductDao productDao;
    private final EtcdService etcdService;
    private final ObjectMapper objectMapper;

    public PagedResponse<ProductDto.Summary> getProducts(String tag, int page, int size, int node) {
        String normalizedTag = (tag == null || tag.isBlank()) ? "ALL" : tag.trim();
        String cacheKey = String.format("%snode%d:tag:%s:p%d:s%d", CACHE_PREFIX, node, normalizedTag, page, size);

        String cachedJson = etcdService.get(cacheKey);
        if (cachedJson != null) {
            try {
                log.debug("cache hit для ключа: {}", cacheKey);
                return objectMapper.readValue(cachedJson, new TypeReference<PagedResponse<ProductDto.Summary>>() {});
            } catch (Exception e) {
                log.warn("ошибка чтения кеша из etcd, идем в CouchDB: {}", e.getMessage());
            }
        }

        log.debug("cache miss для ключа: {}", cacheKey);
        List<Product> fetched = productDao.findAllPaged(
                "ALL".equals(normalizedTag) ? null : normalizedTag,
                size + 1,
                page * size,
                node
        );

        boolean hasNext = fetched.size() > size;
        List<Product> pageEntities = hasNext ? fetched.subList(0, size) : fetched;

        List<ProductDto.Summary> pageItems = pageEntities.stream()
                .map(ProductDto::toSummary)
                .toList();

        PagedResponse<ProductDto.Summary> response = PagedResponse.<ProductDto.Summary>builder()
                .items(pageItems)
                .page(page)
                .size(size)
                .hasNext(hasNext)
                .build();

        try {
            etcdService.putTemporary(cacheKey, objectMapper.writeValueAsString(response), CACHE_TTL_SECONDS);
        } catch (Exception e) {
            log.warn("не удалось записать страницу товаров в кеш etcd: {}", e.getMessage());
        }

        return response;
    }

    public ProductDto.Details getById(String id, boolean includeConflicts, int node) {
        Product product = findEntityById(id, includeConflicts, node);
        return ProductDto.toDetails(product);
    }

    public ProductDto.Details create(ProductDto.SaveRequest request, List<MultipartFile> files, int node) {
        Product product = Product.builder()
                .name(request.getName())
                .description(request.getDescription())
                .price(request.getPrice())
                .tags(request.getTags() != null ? request.getTags() : List.of())
                .build();

        Product saved = productDao.save(product, node);

        if (files != null && !files.isEmpty()) {
            attachFiles(saved, files, node);
            saved = findEntityById(saved.getId(), false, node);
        }

        invalidateCacheAndNotify();
        return ProductDto.toDetails(saved);
    }

    public ProductDto.Details update(String id, ProductDto.SaveRequest request, List<MultipartFile> newFiles, int node) {
        Product existing = findEntityById(id, false, node);

        existing.setName(request.getName());
        existing.setDescription(request.getDescription());
        existing.setPrice(request.getPrice());
        existing.setTags(request.getTags() != null ? request.getTags() : List.of());

        Product updated = productDao.save(existing, node);

        if (newFiles != null && !newFiles.isEmpty()) {
            attachFiles(updated, newFiles, node);
            updated = findEntityById(updated.getId(), false, node);
        }

        invalidateCacheAndNotify();
        return ProductDto.toDetails(updated);
    }

    public ProductDto.Details uploadAttachments(String id, List<MultipartFile> files, int node) {
        Product existing = findEntityById(id, false, node);
        if (files != null && !files.isEmpty()) {
            attachFiles(existing, files, node);
        }
        invalidateCacheAndNotify();
        return getById(existing.getId(), false, node);
    }

    public ProductDto.Details removeAttachment(String id, String filename, int node) {
        Product existing = findEntityById(id, false, node);
        productDao.removeAttachment(existing.getId(), existing.getRev(), filename, node);

        invalidateCacheAndNotify();
        return getById(existing.getId(), false, node);
    }

    public ResponseEntity<byte[]> getAttachment(String id, String filename, int node) {
        return productDao.getAttachment(id, filename, node);
    }

    public void delete(String id, int node) {
        Product existing = findEntityById(id, false, node);
        productDao.delete(existing.getId(), existing.getRev(), node);

        invalidateCacheAndNotify();
    }

    public ProductDto.Details resolveConflicts(String id, int node) {
        Product resolved = productDao.resolveConflicts(id, node);
        invalidateCacheAndNotify();
        return ProductDto.toDetails(resolved);
    }

    private Product findEntityById(String id, boolean includeConflicts, int node) {
        return productDao.findById(id, includeConflicts, node)
                .orElseThrow(() -> new RuntimeException("товар не найден: " + id));
    }

    private void attachFiles(Product product, List<MultipartFile> files, int node) {
        String currentRev = product.getRev();
        for (MultipartFile file : files) {
            if (file.isEmpty()) continue;
            try {
                String filename = (file.getOriginalFilename() != null && !file.getOriginalFilename().isBlank())
                        ? file.getOriginalFilename()
                        : "image_" + UUID.randomUUID();
                String contentType = (file.getContentType() != null)
                        ? file.getContentType()
                        : "application/octet-stream";

                currentRev = productDao.addAttachment(
                        product.getId(),
                        currentRev,
                        filename,
                        file.getBytes(),
                        contentType,
                        node
                );
            } catch (IOException e) {
                throw new RuntimeException("ошибка чтения загружаемого файла: " + file.getOriginalFilename(), e);
            }
        }
        product.setRev(currentRev);
    }

    private void invalidateCacheAndNotify() {
        etcdService.deleteByPrefix(CACHE_PREFIX);
        messagingTemplate.convertAndSend("/topic/products", "CATALOG_UPDATED");
    }
}
