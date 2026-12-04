package com.lab.demo.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.cognito")
public class CognitoProperties {

	/**
	 * Optional Cognito App Client ID. When configured, JWTs must match either
	 * the {@code client_id} claim (access token) or {@code aud} claim (ID token).
	 */
	private String appClientId;
}
