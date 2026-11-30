package com.fitness.nosql_lab1.services;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import com.fitness.nosql_lab1.db.repos.OrderDao;
import com.fitness.nosql_lab1.db.repos.UserDao;
import com.fitness.nosql_lab1.db.db_services.EtcdService;
import com.fitness.nosql_lab1.dtos.CartDto;
import com.fitness.nosql_lab1.dtos.OrderDto;
import com.fitness.nosql_lab1.dtos.PagedResponse;
import com.fitness.nosql_lab1.objects.order.Order;
import com.fitness.nosql_lab1.objects.order.OrderItem;
import com.fitness.nosql_lab1.objects.user.User;
import com.fitness.nosql_lab1.objects.user.UserData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {
    private final SimpMessagingTemplate messagingTemplate;

    private static final String CONFIRM_CODE_PREFIX = "code:";
    private static final long CONFIRM_TTL_SECONDS = 300;

    private final OrderDao orderDao;
    private final UserDao userDao;
    private final CartService cartService;
    private final EtcdService etcdService;

    private final SecureRandom random = new SecureRandom();

    public OrderDto.CreateResponse createOrderFromCart(String username, int node) {
        CartDto.CartResponse cart = cartService.getCart(username, node);
        if (cart.getItems().isEmpty()) {
            throw new IllegalStateException("корзина пуста или все товары в ней устарели");
        }

        User user = userDao.findById(username, node)
                .orElseThrow(() -> new RuntimeException("пользователь не найден: " + username));

        UserData embeddedUser = UserData.builder()
                .id(user.getId())
                .username(user.getUsername())
                .role(user.getRole())
                .createdAt(user.getCreatedAt())
                .build();

        List<OrderItem> orderItems = cart.getItems().stream()
                .map(cartItem -> OrderItem.builder()
                        .product(OrderItem.ProductSnapshot.builder()
                                .id(cartItem.getProduct().getId())
                                .name(cartItem.getProduct().getName())
                                .price(cartItem.getProduct().getPrice())
                                .build())
                        .quantity(cartItem.getQuantity())
                        .subtotal(cartItem.getSubtotal())
                        .build())
                .toList();

        Order order = Order.builder()
                .user(embeddedUser)
                .items(orderItems)
                .totalPrice(cart.getTotalPrice())
                .build();

        Order savedOrder = orderDao.create(order, node);
        cartService.clearCart(username);

        String code = String.valueOf(1000 + random.nextInt(9000));
        etcdService.putTemporary(CONFIRM_CODE_PREFIX + savedOrder.getId(), code, CONFIRM_TTL_SECONDS);

        notifyOrdersUpdated();

        return OrderDto.CreateResponse.builder()
                .order(OrderDto.toDetails(savedOrder))
                .confirmationCode(code)
                .expiresInSeconds(CONFIRM_TTL_SECONDS)
                .build();
    }

    public OrderDto.Details confirmOrder(String orderId, String username, String inputCode, int node) {
        Order order = getOrderAndCheckOwner(orderId, username, node);

        if (order.getStatus() != Order.Status.NEW) {
            throw new IllegalStateException("подтвердить можно только новый заказ (текущий статус: " + order.getStatus() + ")");
        }

        String redisKey = CONFIRM_CODE_PREFIX + order.getId();
        String expectedCode = etcdService.get(redisKey);

        if (expectedCode == null) {
            orderDao.updateStatus(order, Order.Status.DELETED, node);
            throw new IllegalStateException("время подтверждения истекло, заказ переведен в статус 'удален'");
        }

        if (!expectedCode.equals(inputCode.trim())) {
            throw new IllegalArgumentException("неверный код подтверждения");
        }

        etcdService.delete(redisKey);
        Order updated = orderDao.updateStatus(order, Order.Status.CONFIRMED, node);

        notifyOrdersUpdated();

        return OrderDto.toDetails(updated);
    }

    public OrderDto.Details cancelByUser(String orderId, String username, int node) {
        Order order = getOrderAndCheckOwner(orderId, username, node);

        if (order.getStatus() != Order.Status.NEW && order.getStatus() != Order.Status.CONFIRMED) {
            throw new IllegalStateException("нельзя отменить заказ в статусе " + order.getStatus());
        }

        etcdService.delete(CONFIRM_CODE_PREFIX + order.getId());
        Order updated = orderDao.updateStatus(order, Order.Status.DELETED, node);

        notifyOrdersUpdated();

        return OrderDto.toDetails(updated);
    }

    public OrderDto.Details moderateOrder(String orderId, Order.Status decision, int node) {
        if (decision != Order.Status.ACCEPTED && decision != Order.Status.REJECTED) {
            throw new IllegalArgumentException("модератор может перевести заказ только в статус 'принят' или 'отклонён'");
        }

        Order order = orderDao.findById(orderId, false, node)
                .orElseThrow(() -> new RuntimeException("заказ не найден: " + orderId));

        if (order.getStatus() != Order.Status.CONFIRMED) {
            throw new IllegalStateException("модератор может обработать только заказ в статусе 'подтверждён' (сейчас: " + order.getStatus() + ")");
        }

        Order updated = orderDao.updateStatus(order, decision, node);

        notifyOrdersUpdated();

        return OrderDto.toDetails(updated);
    }

    public OrderDto.Details getById(String orderId, boolean includeConflicts, int node) {
        Order order = orderDao.findById(orderId, includeConflicts, node)
                .orElseThrow(() -> new RuntimeException("заказ не найден: " + orderId));
        return OrderDto.toDetails(order);
    }

    public PagedResponse<OrderDto.Summary> getUserOrders(String username, Order.Status status, int page, int size, int node) {
        List<Order> fetched = orderDao.findAllForUser(username, status, size + 1, page * size, node);
        return buildPagedResponse(fetched, page, size);
    }

    public PagedResponse<OrderDto.Summary> getModeratorOrders(Order.Status status, int page, int size, int node) {
        List<Order> fetched = orderDao.findAllForModerator(status, size + 1, page * size, node);
        return buildPagedResponse(fetched, page, size);
    }

    public OrderDao.StatusAnalytics getStatusAnalytics(int node) {
        return orderDao.getStatusChangeAnalytics(node);
    }

    public OrderDto.Details resolveConflicts(String orderId, int node) {
        Order resolved = orderDao.resolveConflicts(orderId, node);

        notifyOrdersUpdated();

        return OrderDto.toDetails(resolved);
    }

    private Order getOrderAndCheckOwner(String orderId, String username, int node) {
        Order order = orderDao.findById(orderId, false, node)
                .orElseThrow(() -> new RuntimeException("заказ не найден: " + orderId));

        String expectedUserId = userDao.buildId(username);
        String actualUserId = (order.getUser() != null) ? order.getUser().getId() : order.getUserId();

        if (!expectedUserId.equals(actualUserId)) {
            throw new SecurityException("доступ запрещен: заказ принадлежит другому пользователю");
        }
        return order;
    }

    private PagedResponse<OrderDto.Summary> buildPagedResponse(List<Order> fetched, int page, int size) {
        boolean hasNext = fetched.size() > size;
        List<Order> pageEntities = hasNext ? fetched.subList(0, size) : fetched;

        List<OrderDto.Summary> pageItems = pageEntities.stream()
                .map(OrderDto::toSummary)
                .toList();

        return PagedResponse.<OrderDto.Summary>builder()
                .items(pageItems)
                .page(page)
                .size(size)
                .hasNext(hasNext)
                .build();
    }

    private void notifyOrdersUpdated() {
        messagingTemplate.convertAndSend("/topic/orders", "ORDERS_UPDATED");
    }
}