package com.lab.demo.weather;

import com.lab.demo.weather.dto.WeatherResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/weather")
@RequiredArgsConstructor
public class WeatherController {

	private final WeatherService weatherService;

	@GetMapping
	public ResponseEntity<WeatherResponse> getWeather(
			@RequestParam(required = false) Double lat,
			@RequestParam(required = false) Double lon
	) {
		return ResponseEntity.ok(weatherService.getWeather(lat, lon));
	}
}
