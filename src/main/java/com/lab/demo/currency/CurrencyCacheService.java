package com.lab.demo.currency;

import com.lab.demo.config.CacheConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CurrencyCacheService {

	private final CurrencyGateway currencyGateway;

	@Cacheable(cacheNames = CacheConfig.CURRENCY_CACHE, key = "#baseCurrency")
	public CurrencyGateway.BaseRatesResult getCachedRates(String baseCurrency) {
		return currencyGateway.fetchLatestRates(baseCurrency);
	}

	@CacheEvict(cacheNames = CacheConfig.CURRENCY_CACHE, key = "#baseCurrency")
	public void evictRates(String baseCurrency) {
		// Cache eviction handled by Spring Cache annotation.
	}
}
