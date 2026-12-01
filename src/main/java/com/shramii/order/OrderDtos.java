package com.shramii.order;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

public final class OrderDtos {
    private OrderDtos() {
    }

    public record CreateOrderRequest(
            @NotBlank @Size(max = 200) String item,
            @NotBlank @Size(max = 300) String address,
            @NotNull @DecimalMin("1.00") @DecimalMax("1000000.00") BigDecimal amount) {
    }

    public record AssignRequest(@NotNull Long agentId) {
    }

    public record StatusRequest(@NotNull OrderStatus status) {
    }

    public record OrderResponse(Long id, String item, String address, BigDecimal amount, OrderStatus status,
                                Long customerId, String customerName, Long agentId, String agentName,
                                Instant createdAt) {
        public static OrderResponse from(DeliveryOrder o) {
            return new OrderResponse(o.getId(), o.getItem(), o.getAddress(), o.getAmount(), o.getStatus(),
                    o.getCustomer().getId(), o.getCustomer().getName(),
                    o.getAgent() == null ? null : o.getAgent().getId(),
                    o.getAgent() == null ? null : o.getAgent().getName(),
                    o.getCreatedAt());
        }
    }
}
