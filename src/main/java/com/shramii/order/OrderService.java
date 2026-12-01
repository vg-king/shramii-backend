package com.shramii.order;

import com.shramii.common.BadRequestException;
import com.shramii.common.ConflictException;
import com.shramii.common.NotFoundException;
import com.shramii.common.PageResponse;
import com.shramii.order.OrderDtos.CreateOrderRequest;
import com.shramii.order.OrderDtos.OrderResponse;
import com.shramii.security.UserPrincipal;
import com.shramii.user.AppUser;
import com.shramii.user.Role;
import com.shramii.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderService {
    private static final int MAX_PAGE_SIZE = 50;
    private final OrderRepository orders;
    private final UserRepository users;

    @Transactional
    public OrderResponse create(UserPrincipal user, CreateOrderRequest req) {
        AppUser customer = users.findById(user.id()).orElseThrow(() -> new NotFoundException("User not found"));
        DeliveryOrder o = new DeliveryOrder();
        o.setCustomer(customer);
        o.setItem(req.item().trim());
        o.setAddress(req.address().trim());
        o.setAmount(req.amount());
        return OrderResponse.from(orders.save(o));
    }

    /** Role-aware, always paginated: admin sees all, agent sees assigned, customer sees own. */
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> list(UserPrincipal user, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<DeliveryOrder> result = switch (user.role()) {
            case ADMIN -> orders.findAll(pageable);
            case AGENT -> orders.findByAgentId(user.id(), pageable);
            case CUSTOMER -> orders.findByCustomerId(user.id(), pageable);
        };
        return PageResponse.of(result.map(OrderResponse::from));
    }

    @Transactional(readOnly = true)
    public OrderResponse get(UserPrincipal user, Long id) {
        DeliveryOrder o = find(id);
        boolean allowed = user.role() == Role.ADMIN
                || (o.getCustomer().getId().equals(user.id()))
                || (o.getAgent() != null && o.getAgent().getId().equals(user.id()));
        if (!allowed) {
            throw new AccessDeniedException("Not your order");
        }
        return OrderResponse.from(o);
    }

    @Transactional
    public OrderResponse assign(Long orderId, Long agentId) {
        DeliveryOrder o = find(orderId);
        if (o.getStatus() != OrderStatus.PAID) {
            throw new ConflictException("Only PAID orders can be assigned (current: " + o.getStatus() + ")");
        }
        AppUser agent = users.findById(agentId).orElseThrow(() -> new NotFoundException("Agent not found"));
        if (agent.getRole() != Role.AGENT) {
            throw new BadRequestException("User " + agentId + " is not an AGENT");
        }
        o.setAgent(agent);
        o.moveTo(OrderStatus.ASSIGNED);
        return OrderResponse.from(o);
    }

    @Transactional
    public OrderResponse updateStatus(UserPrincipal agent, Long orderId, OrderStatus target) {
        DeliveryOrder o = find(orderId);
        if (o.getAgent() == null || !o.getAgent().getId().equals(agent.id())) {
            throw new AccessDeniedException("Order is not assigned to you");
        }
        if (target != OrderStatus.DELIVERED) {
            throw new BadRequestException("Agents can only mark an order DELIVERED");
        }
        o.moveTo(target);
        return OrderResponse.from(o);
    }

    /** Cheap existence checks (no entity loading) used by WebSocket auth and the location endpoint. */
    @Transactional(readOnly = true)
    public boolean canAccess(UserPrincipal user, Long orderId) {
        return switch (user.role()) {
            case ADMIN -> true;
            case CUSTOMER -> orders.existsByIdAndCustomerId(orderId, user.id());
            case AGENT -> orders.existsByIdAndAgentId(orderId, user.id());
        };
    }

    private DeliveryOrder find(Long id) {
        return orders.findById(id).orElseThrow(() -> new NotFoundException("Order " + id + " not found"));
    }
}
