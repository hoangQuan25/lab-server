package com.lab.demo.weather.dto;

import java.time.LocalDate;

public record DailyForecastDto(
		LocalDate date,
		int weatherCode,
		double tempMax,
		double tempMin
) {
}
