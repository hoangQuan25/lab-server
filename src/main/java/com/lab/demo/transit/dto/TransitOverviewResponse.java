package com.lab.demo.transit.dto;

import java.time.Instant;
import java.util.List;

public record TransitOverviewResponse(
		boolean configured,
		Instant fetchedAt,
		List<TransitLineStatusDto> lines
) {
}
