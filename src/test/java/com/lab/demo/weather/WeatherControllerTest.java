package com.lab.demo.weather;

import com.lab.demo.config.CacheConfig;
import com.lab.demo.weather.dto.DailyForecastDto;
import com.lab.demo.weather.dto.WeatherResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@SuppressWarnings("null")
class WeatherControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private CacheManager cacheManager;

	@MockitoBean
	private WeatherGateway weatherGateway;

	@BeforeEach
	void clearCache() {
		Cache cache = cacheManager.getCache(CacheConfig.WEATHER_CACHE);
		if (cache != null) {
			cache.clear();
		}
	}

	@Test
	void weatherRejectsUnauthenticatedRequest() throws Exception {
		mockMvc.perform(get("/api/v1/weather"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void returnsDefaultLocationAndCachesRoundedCoordinates() throws Exception {
		when(weatherGateway.fetchWeather(anyDouble(), anyDouble(), anyBoolean(), anyString()))
				.thenAnswer(inv -> new WeatherResponse(
						Boolean.TRUE.equals(inv.getArgument(2)) ? "Tokyo" : "Hà Nội",
						inv.getArgument(2),
						inv.getArgument(0),
						inv.getArgument(1),
						21.5,
						2,
						24.0,
						16.0,
						List.of(
								new DailyForecastDto(LocalDate.of(2026, 12, 7), 1, 23.0, 15.0),
								new DailyForecastDto(LocalDate.of(2026, 12, 8), 3, 20.0, 14.0),
								new DailyForecastDto(LocalDate.of(2026, 12, 9), 61, 18.0, 13.0)
						),
						Instant.now()
				));

		// Default location
		mockMvc.perform(get("/api/v1/weather")
						.with(jwt().jwt(b -> b.subject("user-1"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.locationName", is("Tokyo")))
				.andExpect(jsonPath("$.isDefaultLocation", is(true)))
				.andExpect(jsonPath("$.dailyForecast", hasSize(3)));

		// Explicit coordinates: two nearby readings rounding to (21.03, 105.85) hit cache once
		mockMvc.perform(get("/api/v1/weather")
						.param("lat", "21.0281")
						.param("lon", "105.8542")
						.with(jwt().jwt(b -> b.subject("user-1"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.locationName", is("Hà Nội")))
				.andExpect(jsonPath("$.isDefaultLocation", is(false)));

		mockMvc.perform(get("/api/v1/weather")
						.param("lat", "21.0294")
						.param("lon", "105.8511")
						.with(jwt().jwt(b -> b.subject("user-1"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.locationName", is("Hà Nội")));

		verify(weatherGateway, times(1)).fetchWeather(35.68, 139.77, true, "Tokyo");
		verify(weatherGateway, times(1)).fetchWeather(21.03, 105.85, false, "Tokyo");
	}

	@Test
	void rejectsPartialOrOutOfRangeCoordinates() throws Exception {
		mockMvc.perform(get("/api/v1/weather")
						.param("lat", "21.0")
						.with(jwt().jwt(b -> b.subject("user-1"))))
				.andExpect(status().isBadRequest());

		mockMvc.perform(get("/api/v1/weather")
						.param("lat", "95.0")
						.param("lon", "105.0")
						.with(jwt().jwt(b -> b.subject("user-1"))))
				.andExpect(status().isBadRequest());
	}
}
