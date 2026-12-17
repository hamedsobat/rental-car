package com.hamedsobat.carrental.messaging.event;

import java.util.UUID;

public record ReservationEvent(UUID eventId, String type, UUID reservationId, String reference, String customerId) { }
