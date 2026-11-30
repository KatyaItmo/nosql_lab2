package com.fitness.nosql_lab1.rest;

import com.fitness.nosql_lab1.db.repos.OrderDao;
import com.fitness.nosql_lab1.dtos.OrderDto;
import com.fitness.nosql_lab1.dtos.PagedResponse;
import com.fitness.nosql_lab1.objects.order.Order;
import com.fitness.nosql_lab1.services.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<OrderDto.CreateResponse> createOrder(
            Authentication authentication,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.createOrderFromCart(authentication.getName(), node));
    }

    @PostMapping("/{id}/confirm")
    public ResponseEntity<OrderDto.Details> confirmOrder(
            @PathVariable String id,
            @RequestParam String code,
            Authentication authentication,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(orderService.confirmOrder(id, authentication.getName(), code, node));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<OrderDto.Details> cancelOrder(
            @PathVariable String id,
            Authentication authentication,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(orderService.cancelByUser(id, authentication.getName(), node));
    }

    @PatchMapping("/{id}/moderate")
    public ResponseEntity<OrderDto.Details> moderateOrder(
            @PathVariable String id,
            @RequestParam Order.Status decision,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(orderService.moderateOrder(id, decision, node));
    }

    @GetMapping("/my")
    public ResponseEntity<PagedResponse<OrderDto.Summary>> getMyOrders(
            Authentication authentication,
            @RequestParam(required = false) Order.Status status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(
                orderService.getUserOrders(authentication.getName(), status, page, size, node)
        );
    }

    @GetMapping("/moderator")
    public ResponseEntity<PagedResponse<OrderDto.Summary>> getModeratorOrders(
            @RequestParam(required = false) Order.Status status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(orderService.getModeratorOrders(status, page, size, node));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderDto.Details> getOrderById(
            @PathVariable String id,
            @RequestParam(defaultValue = "1") int node,
            Authentication authentication
    ) {
        if (isModerator(authentication)) {
            return ResponseEntity.ok(orderService.getById(id, true, node));
        }
        OrderDto.Details details = orderService.resolveConflicts(id, node);
        if (!details.getCustomerUsername().equals(authentication.getName())) {
            throw new SecurityException("доступ запрещен: заказ принадлежит другому пользователю");
        }
        return ResponseEntity.ok(details);
    }

    @GetMapping("/analytics")
    public ResponseEntity<OrderDao.StatusAnalytics> getStatusAnalytics(
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(orderService.getStatusAnalytics(node));
    }

    @PostMapping("/{id}/resolve")
    public ResponseEntity<OrderDto.Details> resolveConflicts(
            @PathVariable String id,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(orderService.resolveConflicts(id, node));
    }

    private boolean isModerator(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_MODERATOR".equals(a.getAuthority()));
    }
}
