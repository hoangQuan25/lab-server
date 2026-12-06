package com.lab.demo.currency;

import com.lab.demo.currency.dto.CurrencyRateResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class CurrencyService {

	private static final Pattern CURRENCY_CODE_PATTERN = Pattern.compile("^[A-Z]{3}$");

	private final CurrencyCacheService currencyCacheService;

	public CurrencyRateResponse getExchangeRate(String from, String to, boolean refresh) {
		String normalizedFrom = normalizeCode(from, "from");
		String normalizedTo = normalizeCode(to, "to");

		if (normalizedFrom.equals(normalizedTo)) {
			return new CurrencyRateResponse(
					normalizedFrom,
					normalizedTo,
					1.0,
					Instant.now(),
					null
			);
		}

		if (refresh) {
			currencyCacheService.evictRates(normalizedFrom);
		}

		CurrencyGateway.BaseRatesResult baseRates = currencyCacheService.getCachedRates(normalizedFrom);
		Double rate = baseRates.rates().get(normalizedTo);
		if (rate == null || rate <= 0) {
			throw new IllegalArgumentException("Không hỗ trợ mã tiền tệ đích: " + normalizedTo);
		}

		return new CurrencyRateResponse(
				baseRates.baseCode(),
				normalizedTo,
				rate,
				baseRates.fetchedAt(),
				baseRates.providerUpdatedAt()
		);
	}

	private String normalizeCode(String raw, String fieldName) {
		if (raw == null) {
			throw new IllegalArgumentException("Thiếu mã tiền tệ '" + fieldName + "'");
		}
		String normalized = raw.trim().toUpperCase(Locale.ROOT);
		if (!CURRENCY_CODE_PATTERN.matcher(normalized).matches()) {
			throw new IllegalArgumentException("Mã tiền tệ không hợp lệ: " + raw);
		}
		return normalized;
	}
}
