package com.lab.demo.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.demo.exception.ApiErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.security.oauth2.resource.OAuth2ResourceServerProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.util.StringUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableConfigurationProperties({CorsProperties.class, CognitoProperties.class, ApiLoggingProperties.class})
@RequiredArgsConstructor
public class SecurityConfig {

	private final CorsProperties corsProperties;
	private final CognitoProperties cognitoProperties;
	private final ObjectMapper objectMapper;

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		return http
				.csrf(csrf -> csrf.disable())
				.cors(Customizer.withDefaults())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
						.requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
						.requestMatchers("/api/v1/**").authenticated()
						.anyRequest().authenticated()
				)
				.oauth2ResourceServer(oauth2 -> oauth2
						.jwt(Customizer.withDefaults())
						.authenticationEntryPoint(jsonAuthenticationEntryPoint())
						.accessDeniedHandler(jsonAccessDeniedHandler())
				)
				.addFilterAfter(userIdLoggingAttributeFilter(), BearerTokenAuthenticationFilter.class)
				.exceptionHandling(ex -> ex
						.authenticationEntryPoint(jsonAuthenticationEntryPoint())
						.accessDeniedHandler(jsonAccessDeniedHandler())
				)
				.build();
	}

	@Bean
	@ConditionalOnMissingBean(JwtDecoder.class)
	public JwtDecoder jwtDecoder(OAuth2ResourceServerProperties properties) {
		OAuth2ResourceServerProperties.Jwt jwtProps = properties.getJwt();
		String jwkSetUri = jwtProps.getJwkSetUri();
		String issuerUri = jwtProps.getIssuerUri();

		if (!StringUtils.hasText(jwkSetUri) && StringUtils.hasText(issuerUri)) {
			jwkSetUri = issuerUri.replaceAll("/+$", "") + "/.well-known/jwks.json";
		}

		// Build from JWK Set URI directly so container startup does not fail on eager OIDC discovery.
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();

		List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
		if (StringUtils.hasText(issuerUri)) {
			validators.add(JwtValidators.createDefaultWithIssuer(issuerUri));
		} else {
			validators.add(JwtValidators.createDefault());
		}

		if (StringUtils.hasText(cognitoProperties.getAppClientId())) {
			validators.add(cognitoClientIdValidator(cognitoProperties.getAppClientId()));
		}

		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
		return decoder;
	}

	@Bean
	public CorsConfigurationSource corsConfigurationSource() {
		CorsConfiguration config = new CorsConfiguration();
		config.setAllowedOrigins(corsProperties.getAllowedOrigins());
		config.setAllowedMethods(corsProperties.getAllowedMethods());
		config.setAllowedHeaders(corsProperties.getAllowedHeaders());
		config.setExposedHeaders(corsProperties.getExposedHeaders());
		config.setAllowCredentials(corsProperties.isAllowCredentials());
		config.setMaxAge(corsProperties.getMaxAge());

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", config);
		return source;
	}

	private OAuth2TokenValidator<Jwt> cognitoClientIdValidator(String expectedClientId) {
		return jwt -> {
			String tokenUse = jwt.getClaimAsString("token_use");
			if ("access".equals(tokenUse)) {
				String clientId = jwt.getClaimAsString("client_id");
				if (expectedClientId.equals(clientId)) {
					return OAuth2TokenValidatorResult.success();
				}
			} else if ("id".equals(tokenUse)) {
				List<String> audiences = jwt.getAudience();
				if (audiences != null && audiences.contains(expectedClientId)) {
					return OAuth2TokenValidatorResult.success();
				}
			} else {
				// Fallback for tokens without token_use: match either client_id or aud.
				String clientId = jwt.getClaimAsString("client_id");
				List<String> audiences = jwt.getAudience();
				if (expectedClientId.equals(clientId)
						|| (audiences != null && audiences.contains(expectedClientId))) {
					return OAuth2TokenValidatorResult.success();
				}
			}
			return OAuth2TokenValidatorResult.failure(
					new OAuth2Error("invalid_token", "Token was not issued for this Cognito App Client", null)
			);
		};
	}

	private OncePerRequestFilter userIdLoggingAttributeFilter() {
		return new OncePerRequestFilter() {
			@Override
			protected void doFilterInternal(
					@NonNull HttpServletRequest request,
					@NonNull HttpServletResponse response,
					@NonNull FilterChain filterChain
			) throws ServletException, IOException {
				Authentication auth = SecurityContextHolder.getContext().getAuthentication();
				if (auth != null && auth.isAuthenticated() && StringUtils.hasText(auth.getName())) {
					request.setAttribute(ApiLoggingFilter.USER_ID_ATTRIBUTE, auth.getName());
				}
				filterChain.doFilter(request, response);
			}
		};
	}

	private AuthenticationEntryPoint jsonAuthenticationEntryPoint() {
		return (request, response, authException) -> {
			response.setStatus(HttpStatus.UNAUTHORIZED.value());
			response.setContentType(MediaType.APPLICATION_JSON_VALUE);
			ApiErrorResponse body = ApiErrorResponse.of(
					HttpStatus.UNAUTHORIZED.value(),
					HttpStatus.UNAUTHORIZED.getReasonPhrase(),
					"Authentication is required to access this resource"
			);
			objectMapper.writeValue(response.getOutputStream(), body);
		};
	}

	private AccessDeniedHandler jsonAccessDeniedHandler() {
		return (request, response, accessDeniedException) -> {
			response.setStatus(HttpStatus.FORBIDDEN.value());
			response.setContentType(MediaType.APPLICATION_JSON_VALUE);
			ApiErrorResponse body = ApiErrorResponse.of(
					HttpStatus.FORBIDDEN.value(),
					HttpStatus.FORBIDDEN.getReasonPhrase(),
					"Access is denied"
			);
			objectMapper.writeValue(response.getOutputStream(), body);
		};
	}
}
