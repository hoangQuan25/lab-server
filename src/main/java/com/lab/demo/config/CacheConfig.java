package com.lab.demo.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.lab.demo.currency.CurrencyProperties;
import com.lab.demo.news.NewsProperties;
import com.lab.demo.transit.TransitProperties;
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
@EnableConfigurationProperties({WeatherProperties.class, NewsProperties.class, CurrencyProperties.class, TransitProperties.class})
public class CacheConfig {

	public static final String WEATHER_CACHE = "weather";
	public static final String NEWS_FEEDS_CACHE = "news-feeds";
	public static final String CURRENCY_CACHE = "currency-rates";
	public static final String TRANSIT_CACHE = "tokyo-transit";
	public static final String TRANSIT_METADATA_CACHE = "tokyo-transit-metadata";
	public static final String TRANSIT_FARE_CACHE = "tokyo-transit-fare";
	public static final String TRANSIT_TIMETABLE_CACHE = "tokyo-transit-timetable";

	@Bean
	public CacheManager cacheManager(
			WeatherProperties weatherProperties,
			NewsProperties newsProperties,
			CurrencyProperties currencyProperties,
			TransitProperties transitProperties
	) {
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
		CaffeineCache currencyCache = new CaffeineCache(
				CURRENCY_CACHE,
				Objects.requireNonNull(
						Caffeine.newBuilder()
								.maximumSize(50)
								.expireAfterWrite(Duration.ofMinutes(Math.max(1, currencyProperties.getCacheTtlMinutes())))
								.build()
				)
		);
		CaffeineCache transitCache = new CaffeineCache(
				TRANSIT_CACHE,
				Objects.requireNonNull(
						Caffeine.newBuilder()
								.maximumSize(10)
								.expireAfterWrite(Duration.ofMinutes(Math.max(1, transitProperties.getCacheTtlMinutes())))
								.build()
				)
		);
		CaffeineCache transitMetadataCache = new CaffeineCache(
				TRANSIT_METADATA_CACHE,
				Objects.requireNonNull(
						Caffeine.newBuilder()
								.maximumSize(5)
								.expireAfterWrite(Duration.ofHours(6))
								.build()
				)
		);
		CaffeineCache transitFareCache = new CaffeineCache(
				TRANSIT_FARE_CACHE,
				Objects.requireNonNull(
						Caffeine.newBuilder()
								.maximumSize(1000)
								.expireAfterWrite(Duration.ofHours(24))
								.build()
				)
		);
		CaffeineCache transitTimetableCache = new CaffeineCache(
				TRANSIT_TIMETABLE_CACHE,
				Objects.requireNonNull(
						Caffeine.newBuilder()
								.maximumSize(300)
								.expireAfterWrite(Duration.ofMinutes(30))
								.build()
				)
		);

		SimpleCacheManager manager = new SimpleCacheManager();
		manager.setCaches(Objects.requireNonNull(List.of(
				weatherCache,
				newsCache,
				currencyCache,
				transitCache,
				transitMetadataCache,
				transitFareCache,
				transitTimetableCache
		)));
		return manager;
	}
}
