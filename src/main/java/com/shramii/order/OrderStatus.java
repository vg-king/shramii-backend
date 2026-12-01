package com.shramii.order;

public enum OrderStatus {
    CREATED, PAID, ASSIGNED, DELIVERED;


    public boolean canMoveTo(OrderStatus target) {
        return switch (this) {
            case CREATED -> target == PAID;
            case PAID -> target == ASSIGNED;
            case ASSIGNED -> target == DELIVERED;
            case DELIVERED -> false;
        };
    }
}
