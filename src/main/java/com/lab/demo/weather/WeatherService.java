package com.lab.demo.weather;

import com.lab.demo.weather.dto.WeatherResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WeatherService {

	private final WeatherCacheService weatherCacheService;
	private final WeatherProperties weatherProperties;

	public WeatherResponse getWeather(Double lat, Double lon) {
		if ((lat == null) != (lon == null)) {
			throw new IllegalArgumentException("Both lat and lon must be provided together");
		}

		boolean isDefault = (lat == null || lon == null);
		double rawLat = (lat == null) ? weatherProperties.getDefaultLat() : lat;
		double rawLon = (lon == null) ? weatherProperties.getDefaultLon() : lon;

		if (Double.isNaN(rawLat) || Double.isInfinite(rawLat) || rawLat < -90.0 || rawLat > 90.0) {
			throw new IllegalArgumentException("Latitude must be between -90 and 90");
		}
		if (Double.isNaN(rawLon) || Double.isInfinite(rawLon) || rawLon < -180.0 || rawLon > 180.0) {
			throw new IllegalArgumentException("Longitude must be between -180 and 180");
		}

		double roundedLat = roundToTwoDecimals(rawLat);
		double roundedLon = roundToTwoDecimals(rawLon);

		return weatherCacheService.getCachedWeather(roundedLat, roundedLon, isDefault);
	}

	private double roundToTwoDecimals(double value) {
		return Math.round(value * 100.0) / 100.0;
	}
}
