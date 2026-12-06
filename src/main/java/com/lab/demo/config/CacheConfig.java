package com.lab.demo.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.lab.demo.news.NewsProperties;
import com.lab.demo.weather.WeatherProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * Configures Caffeine caches with independent TTLs for weather forecasts and RSS news pools.
 */
@Configuration
@EnableCaching
@EnableConfigurationProperties({WeatherProperties.class, NewsProperties.class})
public class CacheConfig {

	public static final String WEATHER_CACHE = "weather";
	public static final String NEWS_FEEDS_CACHE = "news-feeds";

	@Bean
	public CacheManager cacheManager(WeatherProperties weatherProperties, NewsProperties newsProperties) {
		CaffeineCache weatherCache = new CaffeineCache(
				WEATHER_CACHE,
				Objects.requireNonNull(
						Caffeine.newBuilder()
								.maximumSize(500)
								.expireAfterWrite(Duration.ofMinutes(Math.max(1, weatherProperties.getCacheTtlMinutes())))
								.build()
				)
		);
		CaffeineCache newsCache = new CaffeineCache(
				NEWS_FEEDS_CACHE,
				Objects.requireNonNull(
						Caffeine.newBuilder()
								.maximumSize(50)
								.expireAfterWrite(Duration.ofMinutes(Math.max(1, newsProperties.getCacheTtlMinutes())))
								.build()
				)
		);

		SimpleCacheManager manager = new SimpleCacheManager();
		manager.setCaches(Objects.requireNonNull(List.of(weatherCache, newsCache)));
		return manager;
	}
}
