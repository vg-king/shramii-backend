package com.shramii.tracking;

import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("location_pings")
@CompoundIndex(name = "order_time_idx", def = "{'orderId': 1, 'createdAt': -1}")
@Getter
@Setter
@NoArgsConstructor
public class LocationPing {
    @Id
    private String id;
    private Long orderId;
    private double lat;
    private double lng;


    @Indexed(expireAfterSeconds = 86_400)
    private Instant createdAt;
}
