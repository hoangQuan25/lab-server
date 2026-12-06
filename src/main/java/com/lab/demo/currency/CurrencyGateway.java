package com.lab.demo.currency;

import java.time.Instant;
import java.util.Map;

public interface CurrencyGateway {

	BaseRatesResult fetchLatestRates(String baseCurrency);

	record BaseRatesResult(
			String baseCode,
			Map<String, Double> rates,
			Instant fetchedAt,
			String providerUpdatedAt
	) {
	}
}
