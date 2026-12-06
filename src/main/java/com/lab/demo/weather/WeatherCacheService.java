package com.lab.demo.weather;

import com.lab.demo.config.CacheConfig;
import com.lab.demo.weather.dto.WeatherResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WeatherCacheService {

	private final WeatherGateway weatherGateway;
	private final WeatherProperties weatherProperties;

	@Cacheable(
			cacheNames = CacheConfig.WEATHER_CACHE,
			key = "#latitude + ',' + #longitude + ',' + #isDefaultLocation"
	)
	public WeatherResponse getCachedWeather(double latitude, double longitude, boolean isDefaultLocation) {
		return weatherGateway.fetchWeather(
				latitude,
				longitude,
				isDefaultLocation,
				weatherProperties.getDefaultLocationName()
		);
	}
}
