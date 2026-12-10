package com.lab.demo.transit;

import com.lab.demo.config.CacheConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TransitTimetableCacheService {

	private final TransitGateway transitGateway;
	private final TransitProperties transitProperties;

	@Cacheable(cacheNames = CacheConfig.TRANSIT_TIMETABLE_CACHE, key = "#stationId")
	public List<TransitGateway.OdptStationTimetable> getStationTimetables(String stationId) {
		String apiKey = transitProperties.getApiKey() == null ? "" : transitProperties.getApiKey().trim();
		if (apiKey.isEmpty() || stationId == null || stationId.isBlank()) {
			return List.of();
		}
		return transitGateway.fetchStationTimetables(stationId, apiKey);
	}
}
