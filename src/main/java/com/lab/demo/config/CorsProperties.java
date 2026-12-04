package com.lab.demo.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.cors")
public class CorsProperties {

	private List<String> allowedOrigins = new ArrayList<>(List.of("http://localhost:3000"));
	private List<String> allowedMethods = new ArrayList<>(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
	private List<String> allowedHeaders = new ArrayList<>(List.of("Authorization", "Content-Type"));
	private List<String> exposedHeaders = new ArrayList<>(List.of("Location"));
	private boolean allowCredentials = false;
	private long maxAge = 3600L;
}
