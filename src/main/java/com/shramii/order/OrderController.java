package com.shramii.order;

import com.shramii.common.PageResponse;
import com.shramii.order.OrderDtos.AssignRequest;
import com.shramii.order.OrderDtos.CreateOrderRequest;
import com.shramii.order.OrderDtos.OrderResponse;
import com.shramii.order.OrderDtos.StatusRequest;
import com.shramii.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orderService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER')")
    public OrderResponse create(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody CreateOrderRequest req) {
        return orderService.create(user, req);
    }

    @GetMapping
    public PageResponse<OrderResponse> list(@AuthenticationPrincipal UserPrincipal user,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        return orderService.list(user, page, size);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return orderService.get(user, id);
    }

    @PatchMapping("/{id}/assign")
    @PreAuthorize("hasRole('ADMIN')")
    public OrderResponse assign(@PathVariable Long id, @Valid @RequestBody AssignRequest req) {
        return orderService.assign(id, req.agentId());
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('AGENT')")
    public OrderResponse updateStatus(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                                      @Valid @RequestBody StatusRequest req) {
        return orderService.updateStatus(user, id, req.status());
    }
}
