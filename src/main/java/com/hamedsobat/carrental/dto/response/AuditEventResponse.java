package com.hamedsobat.carrental.dto.response;

import java.time.Instant;
import java.util.UUID;

public record AuditEventResponse(UUID id, String actorId, String action, String entityId, Instant createdAt) { }
