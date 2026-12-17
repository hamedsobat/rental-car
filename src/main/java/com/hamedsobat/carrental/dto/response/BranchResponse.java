package com.hamedsobat.carrental.dto.response;

import java.util.UUID;

public record BranchResponse(UUID id, String name, String city, String address, String timeZone) { }
