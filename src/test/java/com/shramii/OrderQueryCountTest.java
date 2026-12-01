package com.shramii;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.shramii.order.DeliveryOrder;
import com.shramii.order.OrderRepository;
import com.shramii.order.OrderService;
import com.shramii.order.OrderStatus;
import com.shramii.security.UserPrincipal;
import com.shramii.tracking.LocationPingRepository;
import com.shramii.user.AppUser;
import com.shramii.user.Role;
import com.shramii.user.UserRepository;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

/**
 * Measures the N+1 fix. Listing 10 orders (10 different customers + agents) must NOT run 1 + 10 + 10 queries.
 * To get the "before" number for OPTIMIZATION.md, temporarily remove @EntityGraph from OrderRepository.findAll.
 */
@SpringBootTest
@ActiveProfiles("test")
class OrderQueryCountTest {
    @Autowired OrderService orderService;
    @Autowired OrderRepository orders;
    @Autowired UserRepository users;
    @Autowired EntityManagerFactory emf;
    @MockBean LocationPingRepository pings;

    @Test
    void listingOrdersUsesConstantNumberOfQueries() {
        for (int i = 0; i < 10; i++) {
            AppUser c = users.save(user("qc-cust" + i + "@test.com", Role.CUSTOMER));
            AppUser a = users.save(user("qc-agent" + i + "@test.com", Role.AGENT));
            DeliveryOrder o = new DeliveryOrder();
            o.setCustomer(c);
            o.setAgent(a);
            o.setItem("Item " + i);
            o.setAddress("Addr");
            o.setAmount(new BigDecimal("100.00"));
            o.setStatus(OrderStatus.ASSIGNED);
            orders.save(o);
        }
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();

        orderService.list(new UserPrincipal(0L, "admin@test.com", Role.ADMIN), 0, 20);

        long queries = stats.getPrepareStatementCount();
        System.out.println("SQL statements for listing orders: " + queries);
        assertTrue(queries <= 2, "Expected <= 2 statements but got " + queries + " (N+1 problem?)");
    }

    private AppUser user(String email, Role role) {
        AppUser u = new AppUser();
        u.setName(email);
        u.setEmail(email);
        u.setPasswordHash("hash");
        u.setRole(role);
        return u;
    }
}
