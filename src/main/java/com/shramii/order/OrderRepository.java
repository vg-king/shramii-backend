package com.shramii.order;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<DeliveryOrder, Long> {

    @Override
    @EntityGraph(attributePaths = {"customer", "agent"})
    Page<DeliveryOrder> findAll(Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"customer", "agent"})
    Optional<DeliveryOrder> findById(Long id);

    @EntityGraph(attributePaths = {"customer", "agent"})
    Page<DeliveryOrder> findByCustomerId(Long customerId, Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "agent"})
    Page<DeliveryOrder> findByAgentId(Long agentId, Pageable pageable);

    boolean existsByIdAndCustomerId(Long id, Long customerId);

    boolean existsByIdAndAgentId(Long id, Long agentId);

    boolean existsByIdAndAgentIdAndStatus(Long id, Long agentId, OrderStatus status);
}
