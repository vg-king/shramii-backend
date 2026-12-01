package com.shramii;

import com.shramii.order.DeliveryOrder;
import com.shramii.order.OrderStatus;
import com.shramii.user.AppUser;
import com.shramii.user.Role;
import java.math.BigDecimal;

public final class TestData {
    private TestData() {
    }

    public static AppUser user(Long id, Role role) {
        AppUser u = new AppUser();
        u.setId(id);
        u.setName("User" + id);
        u.setEmail("user" + id + "@test.com");
        u.setPasswordHash("hash");
        u.setRole(role);
        return u;
    }

    public static DeliveryOrder order(Long id, AppUser customer, OrderStatus status) {
        DeliveryOrder o = new DeliveryOrder();
        o.setId(id);
        o.setCustomer(customer);
        o.setItem("Parcel");
        o.setAddress("Bhubaneswar");
        o.setAmount(new BigDecimal("250.00"));
        o.setStatus(status);
        return o;
    }
}
