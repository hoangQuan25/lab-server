package com.lab.demo.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.logging")
public class ApiLoggingProperties {

	private boolean enabled = true;
	private boolean includeHealth = false;
	private boolean includeHeaders = false;
	private boolean includePayload = false;
	private boolean prettyPrint = false;
	private int maxPayloadLength = 4096;
}
