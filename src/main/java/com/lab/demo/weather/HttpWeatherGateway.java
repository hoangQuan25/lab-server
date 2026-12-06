package com.lab.demo.weather;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.lab.demo.exception.ExternalServiceException;
import com.lab.demo.weather.dto.DailyForecastDto;
import com.lab.demo.weather.dto.WeatherResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Slf4j
@Component
public class HttpWeatherGateway implements WeatherGateway {

	private static final String FALLBACK_LOCATION_NAME = "Vị trí hiện tại";

	private final RestClient forecastClient;
	private final RestClient geocodeClient;

	public HttpWeatherGateway(WeatherProperties properties) {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(properties.getConnectTimeoutMs());
		requestFactory.setReadTimeout(properties.getReadTimeoutMs());

		this.forecastClient = RestClient.builder()
				.baseUrl(Objects.requireNonNull(properties.getForecastBaseUrl()))
				.requestFactory(requestFactory)
				.build();
		this.geocodeClient = RestClient.builder()
				.baseUrl(Objects.requireNonNull(properties.getReverseGeocodeBaseUrl()))
				.requestFactory(requestFactory)
				.build();
	}

	@Override
	public WeatherResponse fetchWeather(
			double latitude,
			double longitude,
			boolean isDefaultLocation,
			String defaultLocationName
	) {
		OpenMeteoResponse forecast = fetchForecast(latitude, longitude);
		String locationName = isDefaultLocation
				? defaultLocationName
				: resolveLocationName(latitude, longitude);

		List<DailyForecastDto> nextDays = new ArrayList<>();
		OpenMeteoDaily daily = forecast.daily();
		int dayCount = Math.min(
				daily.time().size(),
				Math.min(daily.weatherCode().size(), Math.min(daily.temperatureMax().size(), daily.temperatureMin().size()))
		);

		double todayMax = dayCount > 0 ? daily.temperatureMax().get(0) : forecast.current().temperature2m();
		double todayMin = dayCount > 0 ? daily.temperatureMin().get(0) : forecast.current().temperature2m();

		// Index 0 is today; indices 1..3 are the next 3 days.
		for (int i = 1; i < dayCount && nextDays.size() < 3; i++) {
			nextDays.add(new DailyForecastDto(
					LocalDate.parse(daily.time().get(i)),
					daily.weatherCode().get(i),
					daily.temperatureMax().get(i),
					daily.temperatureMin().get(i)
			));
		}

		return new WeatherResponse(
				locationName,
				isDefaultLocation,
				latitude,
				longitude,
				forecast.current().temperature2m(),
				forecast.current().weatherCode(),
				todayMax,
				todayMin,
				List.copyOf(nextDays),
				Instant.now()
		);
	}

	private OpenMeteoResponse fetchForecast(double latitude, double longitude) {
		try {
			OpenMeteoResponse response = forecastClient.get()
					.uri(uriBuilder -> uriBuilder
							.path("/v1/forecast")
							.queryParam("latitude", latitude)
							.queryParam("longitude", longitude)
							.queryParam("current", "temperature_2m,weather_code")
							.queryParam("daily", "weather_code,temperature_2m_max,temperature_2m_min")
							.queryParam("forecast_days", 4)
							.queryParam("timezone", "auto")
							.build())
					.retrieve()
					.body(OpenMeteoResponse.class);

			if (response == null || response.current() == null || response.daily() == null
					|| response.daily().time() == null) {
				throw new ExternalServiceException("Weather service returned an incomplete forecast");
			}
			return response;
		} catch (ExternalServiceException ex) {
			throw ex;
		} catch (Exception ex) {
			throw new ExternalServiceException("Unable to fetch weather forecast right now", ex);
		}
	}

	private String resolveLocationName(double latitude, double longitude) {
		try {
			BigDataCloudResponse geo = geocodeClient.get()
					.uri(uriBuilder -> uriBuilder
							.path("/data/reverse-geocode-client")
							.queryParam("latitude", latitude)
							.queryParam("longitude", longitude)
							.queryParam("localityLanguage", "vi")
							.build())
					.retrieve()
					.body(BigDataCloudResponse.class);

			if (geo == null) {
				return FALLBACK_LOCATION_NAME;
			}
			String city = geo.city();
			if (StringUtils.hasText(city) && city != null) {
				return city.trim();
			}
			String locality = geo.locality();
			if (StringUtils.hasText(locality) && locality != null) {
				return locality.trim();
			}
			String subdiv = geo.principalSubdivision();
			if (StringUtils.hasText(subdiv) && subdiv != null) {
				return subdiv.trim();
			}
			String country = geo.countryName();
			if (StringUtils.hasText(country) && country != null) {
				return country.trim();
			}
			return FALLBACK_LOCATION_NAME;
		} catch (Exception ex) {
			log.warn("Reverse geocoding failed for ({}, {}): {}", latitude, longitude, ex.getMessage());
			return FALLBACK_LOCATION_NAME;
		}
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OpenMeteoResponse(OpenMeteoCurrent current, OpenMeteoDaily daily) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OpenMeteoCurrent(
			@JsonProperty("temperature_2m") double temperature2m,
			@JsonProperty("weather_code") int weatherCode
	) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OpenMeteoDaily(
			List<String> time,
			@JsonProperty("weather_code") List<Integer> weatherCode,
			@JsonProperty("temperature_2m_max") List<Double> temperatureMax,
			@JsonProperty("temperature_2m_min") List<Double> temperatureMin
	) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record BigDataCloudResponse(
			String city,
			String locality,
			String principalSubdivision,
			String countryName
	) {
	}
}
