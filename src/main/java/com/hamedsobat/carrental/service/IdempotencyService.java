package com.hamedsobat.carrental.service;

import com.hamedsobat.carrental.dto.request.CreateReservationRequest;
import com.hamedsobat.carrental.entity.IdempotencyKeyEntity;
import com.hamedsobat.carrental.entity.id.IdempotencyKeyId;
import com.hamedsobat.carrental.exception.BusinessConflictException;
import com.hamedsobat.carrental.repository.IdempotencyKeyRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class IdempotencyService {
    private static final Pattern KEY_PATTERN = Pattern.compile("[A-Za-z0-9._:-]{1,100}");

    @Autowired
    private IdempotencyKeyRepository idempotencyKeyRepository;

    /** A unique insert serializes simultaneous retries before a reservation exists. */
    public Optional<UUID> claimOrFindReservation(
            String customerId, String idempotencyKey, CreateReservationRequest request) {
        if (idempotencyKey == null || !KEY_PATTERN.matcher(idempotencyKey).matches()) {
            throw new IllegalArgumentException(
                    "Provide an Idempotency-Key of 1-100 letters, digits, dots, colons, underscores or hyphens");
        }

        String requestHash = fingerprint(request);
        boolean claimed = idempotencyKeyRepository.claim(customerId, idempotencyKey, requestHash) != 0;
        if (claimed) {
            return Optional.empty();
        }

        IdempotencyKeyEntity existing = findKey(customerId, idempotencyKey);
        if (!requestHash.equals(existing.getRequestHash())) {
            throw new BusinessConflictException("IDEMPOTENCY_CONFLICT",
                    "This request key was already used with different booking details");
        }
        return Optional.of(existing.getReservationId());
    }

    public void complete(String customerId, String idempotencyKey, UUID reservationId) {
        findKey(customerId, idempotencyKey).complete(reservationId);
    }

    private IdempotencyKeyEntity findKey(String customerId, String idempotencyKey) {
        return idempotencyKeyRepository.findById(new IdempotencyKeyId(customerId, idempotencyKey)).orElseThrow();
    }

    private static String fingerprint(CreateReservationRequest request) {
        // Existing keys store hashes of this exact field order and separator.
        String canonicalRequest = request.branchId() + "|" + request.carType()
                + "|" + request.startsAt() + "|" + request.days();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonicalRequest.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", exception);
        }
    }
}
