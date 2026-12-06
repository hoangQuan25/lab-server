package com.lab.demo.currency.dto;

import java.time.Instant;

public record CurrencyRateResponse(
		String base,
		String target,
		double rate,
		Instant fetchedAt,
		String providerUpdatedAt
) {
}
