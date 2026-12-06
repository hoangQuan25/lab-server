package com.lab.demo.config;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.StringUtils;

/**
 * Extracts and validates the Cognito user identifier ({@code sub}) from an authenticated JWT.
 */
public final class AuthenticatedUserResolver {

	private AuthenticatedUserResolver() {
	}

	public static String extractUserId(Jwt jwt) {
		if (jwt == null || !StringUtils.hasText(jwt.getSubject())) {
			throw new AuthenticationCredentialsNotFoundException("JWT subject (sub) claim is missing");
		}
		return jwt.getSubject();
	}
}
