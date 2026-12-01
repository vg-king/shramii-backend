package com.shramii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.shramii.common.BadRequestException;
import com.shramii.common.ConflictException;
import com.shramii.order.DeliveryOrder;
import com.shramii.order.OrderRepository;
import com.shramii.order.OrderService;
import com.shramii.order.OrderStatus;
import com.shramii.security.UserPrincipal;
import com.shramii.user.AppUser;
import com.shramii.user.Role;
import com.shramii.user.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
    @Mock OrderRepository orders;
    @Mock UserRepository users;
    @InjectMocks OrderService service;

    private final AppUser customer = TestData.user(1L, Role.CUSTOMER);
    private final AppUser agent = TestData.user(2L, Role.AGENT);

    @Test
    void adminAssignMovesPaidToAssigned() {
        DeliveryOrder o = TestData.order(10L, customer, OrderStatus.PAID);
        when(orders.findById(10L)).thenReturn(Optional.of(o));
        when(users.findById(2L)).thenReturn(Optional.of(agent));

        service.assign(10L, 2L);

        assertEquals(OrderStatus.ASSIGNED, o.getStatus());
        assertEquals(2L, o.getAgent().getId());
    }

    @Test
    void cannotAssignUnpaidOrder() {
        when(orders.findById(10L)).thenReturn(Optional.of(TestData.order(10L, customer, OrderStatus.CREATED)));

        assertThrows(ConflictException.class, () -> service.assign(10L, 2L));
    }

    @Test
    void cannotAssignToNonAgent() {
        when(orders.findById(10L)).thenReturn(Optional.of(TestData.order(10L, customer, OrderStatus.PAID)));
        when(users.findById(1L)).thenReturn(Optional.of(customer));

        assertThrows(BadRequestException.class, () -> service.assign(10L, 1L));
    }

    @Test
    void customerCannotReadAnotherCustomersOrder() {
        when(orders.findById(10L)).thenReturn(Optional.of(TestData.order(10L, customer, OrderStatus.CREATED)));
        UserPrincipal stranger = new UserPrincipal(99L, "x@test.com", Role.CUSTOMER);

        assertThrows(AccessDeniedException.class, () -> service.get(stranger, 10L));
    }

    @Test
    void assignedAgentCanMarkDelivered() {
        DeliveryOrder o = TestData.order(10L, customer, OrderStatus.ASSIGNED);
        o.setAgent(agent);
        when(orders.findById(10L)).thenReturn(Optional.of(o));

        service.updateStatus(new UserPrincipal(2L, "a@test.com", Role.AGENT), 10L, OrderStatus.DELIVERED);

        assertEquals(OrderStatus.DELIVERED, o.getStatus());
    }

    @Test
    void otherAgentCannotMarkDelivered() {
        DeliveryOrder o = TestData.order(10L, customer, OrderStatus.ASSIGNED);
        o.setAgent(agent);
        when(orders.findById(10L)).thenReturn(Optional.of(o));

        assertThrows(AccessDeniedException.class, () -> service.updateStatus(
                new UserPrincipal(77L, "b@test.com", Role.AGENT), 10L, OrderStatus.DELIVERED));
    }
}
