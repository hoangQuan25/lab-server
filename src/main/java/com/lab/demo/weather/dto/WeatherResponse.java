package com.lab.demo.weather.dto;

import java.time.Instant;
import java.util.List;

public record WeatherResponse(
		String locationName,
		boolean isDefaultLocation,
		double latitude,
		double longitude,
		double currentTemp,
		int weatherCode,
		double todayMax,
		double todayMin,
		List<DailyForecastDto> dailyForecast,
		Instant fetchedAt
) {
}
