package com.shramii.tracking;

import com.shramii.common.NotFoundException;
import com.shramii.order.OrderService;
import com.shramii.security.UserPrincipal;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class TrackingController {
    private final OrderService orderService;
    private final LocationPingRepository pings;


    @GetMapping("/{id}/location")
    public LocationUpdate latest(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        if (!orderService.canAccess(user, id)) {
            throw new AccessDeniedException("Not your order");
        }
        LocationPing p = pings.findFirstByOrderIdOrderByCreatedAtDesc(id)
                .orElseThrow(() -> new NotFoundException("No location yet for order " + id));
        return new LocationUpdate(p.getOrderId(), p.getLat(), p.getLng(), p.getCreatedAt());
    }
}
