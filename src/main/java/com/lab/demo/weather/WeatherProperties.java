package com.lab.demo.weather;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.weather")
public class WeatherProperties {

	private double defaultLat = 35.68;
	private double defaultLon = 139.77;
	private String defaultLocationName = "Tokyo";
	private long cacheTtlMinutes = 45;
	private String forecastBaseUrl = "https://api.open-meteo.com";
	private String reverseGeocodeBaseUrl = "https://api.bigdatacloud.net";
	private int connectTimeoutMs = 3000;
	private int readTimeoutMs = 5000;
}
