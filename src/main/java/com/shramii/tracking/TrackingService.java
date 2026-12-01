package com.shramii.tracking;

import com.shramii.common.BadRequestException;
import com.shramii.common.GeoUtils;
import com.shramii.order.OrderRepository;
import com.shramii.order.OrderStatus;
import com.shramii.security.UserPrincipal;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class TrackingService {
    private static final int MAX_TRACKED_ORDERS = 10_000;

    private final OrderRepository orders;
    private final LocationPingRepository pings;
    private final SimpMessagingTemplate messaging;
    private final double minMoveMeters;

    private final Map<Long, LocationMessage> lastAccepted = Collections.synchronizedMap(
            new LinkedHashMap<Long, LocationMessage>() {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Long, LocationMessage> eldest) {
                    return size() > MAX_TRACKED_ORDERS;
                }
            });

    public TrackingService(OrderRepository orders, LocationPingRepository pings, SimpMessagingTemplate messaging,
                           @Value("${app.tracking.min-move-meters}") double minMoveMeters) {
        this.orders = orders;
        this.pings = pings;
        this.messaging = messaging;
        this.minMoveMeters = minMoveMeters;
    }

    /** @return true if stored + broadcast, false if skipped because the agent barely moved. */
    public boolean record(UserPrincipal agent, LocationMessage msg) {
        validate(msg);
        if (!orders.existsByIdAndAgentIdAndStatus(msg.orderId(), agent.id(), OrderStatus.ASSIGNED)) {
            throw new AccessDeniedException("Order is not assigned to you or not in ASSIGNED state");
        }
        LocationMessage last = lastAccepted.get(msg.orderId());
        if (last != null && GeoUtils.distanceMeters(last.lat(), last.lng(), msg.lat(), msg.lng()) < minMoveMeters) {
            return false; // optimization: no DB write, no broadcast for GPS jitter
        }
        Instant now = Instant.now();
        LocationPing ping = new LocationPing();
        ping.setOrderId(msg.orderId());
        ping.setLat(msg.lat());
        ping.setLng(msg.lng());
        ping.setCreatedAt(now);
        pings.save(ping);
        lastAccepted.put(msg.orderId(), msg);
        messaging.convertAndSend("/topic/order/" + msg.orderId(),
                new LocationUpdate(msg.orderId(), msg.lat(), msg.lng(), now));
        return true;
    }

    private void validate(LocationMessage m) {
        if (m == null || m.orderId() == null || m.lat() < -90 || m.lat() > 90 || m.lng() < -180 || m.lng() > 180) {
            throw new BadRequestException("Invalid location message");
        }
    }
}
