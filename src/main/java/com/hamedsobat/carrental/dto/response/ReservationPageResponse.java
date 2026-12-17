package com.hamedsobat.carrental.dto.response;

import java.util.List;

public record ReservationPageResponse(List<ReservationResponse> items, long total, int page, int size, long upcoming) { }
