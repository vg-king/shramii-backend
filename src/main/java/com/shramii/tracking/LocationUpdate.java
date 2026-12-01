package com.shramii.tracking;

import java.time.Instant;


public record LocationUpdate(Long orderId, double lat, double lng, Instant timestamp) {
}
