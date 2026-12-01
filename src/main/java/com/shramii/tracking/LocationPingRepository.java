package com.shramii.tracking;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface LocationPingRepository extends MongoRepository<LocationPing, String> {
    Optional<LocationPing> findFirstByOrderIdOrderByCreatedAtDesc(Long orderId);
}
