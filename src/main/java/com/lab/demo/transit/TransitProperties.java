package com.lab.demo.transit;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.transit")
public class TransitProperties {

	private String baseUrl = "https://api.odpt.org";
	private String apiKey = "";
	private int cacheTtlMinutes = 3;
	private int connectTimeoutMs = 3000;
	private int readTimeoutMs = 5000;
}
