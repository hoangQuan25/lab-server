package com.lab.demo.weather;

import com.lab.demo.weather.dto.WeatherResponse;

/**
 * Abstraction for fetching weather forecasts and reverse-geocoded location names.
 */
public interface WeatherGateway {

	WeatherResponse fetchWeather(double latitude, double longitude, boolean isDefaultLocation, String defaultLocationName);
}
