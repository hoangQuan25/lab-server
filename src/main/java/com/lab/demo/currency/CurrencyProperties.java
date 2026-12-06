package com.lab.demo.currency;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.currency")
public class CurrencyProperties {

	private String baseUrl = "https://open.er-api.com";
	private int cacheTtlMinutes = 30;
	private int connectTimeoutMs = 3000;
	private int readTimeoutMs = 5000;
}
