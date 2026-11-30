package com.fitness.nosql_lab1.rest;

import com.fitness.nosql_lab1.dtos.PagedResponse;
import com.fitness.nosql_lab1.dtos.ProductDto;
import com.fitness.nosql_lab1.services.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping
    public ResponseEntity<PagedResponse<ProductDto.Summary>> getProducts(
            @RequestParam(required = false) String tag,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(productService.getProducts(tag, page, size, node));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductDto.Details> getProductById(
            @PathVariable String id,
            @RequestParam(defaultValue = "1") int node,
            Authentication authentication
    ) {
        if (isModerator(authentication)) {
            return ResponseEntity.ok(productService.getById(id, true, node));
        }
        return ResponseEntity.ok(productService.resolveConflicts(id, node));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductDto.Details> createProduct(
            @RequestPart("product") ProductDto.SaveRequest request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productService.create(request, files, node));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductDto.Details> updateProduct(
            @PathVariable String id,
            @RequestPart("product") ProductDto.SaveRequest request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(productService.update(id, request, files, node));
    }

    @PostMapping(value = "/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductDto.Details> uploadAttachments(
            @PathVariable String id,
            @RequestPart("files") List<MultipartFile> files,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(productService.uploadAttachments(id, files, node));
    }

    @DeleteMapping("/{id}/attachments/{filename}")
    public ResponseEntity<ProductDto.Details> removeAttachment(
            @PathVariable String id,
            @PathVariable String filename,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(productService.removeAttachment(id, filename, node));
    }

    @GetMapping("/{id}/attachments/{filename}")
    public ResponseEntity<byte[]> getAttachment(
            @PathVariable String id,
            @PathVariable String filename,
            @RequestParam(defaultValue = "1") int node
    ) {
        return productService.getAttachment(id, filename, node);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(
            @PathVariable String id,
            @RequestParam(defaultValue = "1") int node
    ) {
        productService.delete(id, node);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/resolve")
    public ResponseEntity<ProductDto.Details> resolveConflicts(
            @PathVariable String id,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(productService.resolveConflicts(id, node));
    }

    private boolean isModerator(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_MODERATOR".equals(a.getAuthority()));
    }
}
