package com.lab.demo.transit;

import com.lab.demo.config.CacheConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class TransitFareCacheService {

	private final TransitGateway transitGateway;
	private final TransitProperties transitProperties;

	@Cacheable(cacheNames = CacheConfig.TRANSIT_FARE_CACHE, key = "#fromStationId + '->' + #toStationId")
	public Optional<TransitGateway.OdptFare> getFare(String fromStationId, String toStationId) {
		String apiKey = transitProperties.getApiKey() == null ? "" : transitProperties.getApiKey().trim();
		if (apiKey.isEmpty() || fromStationId == null || toStationId == null) {
			return Optional.empty();
		}
		return Optional.ofNullable(transitGateway.fetchFare(fromStationId, toStationId, apiKey));
	}
}
