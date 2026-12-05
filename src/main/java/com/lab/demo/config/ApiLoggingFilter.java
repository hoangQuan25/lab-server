package com.lab.demo.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class ApiLoggingFilter extends OncePerRequestFilter implements Ordered {

	public static final String USER_ID_ATTRIBUTE = ApiLoggingFilter.class.getName() + ".USER_ID";

	private static final Logger API_LOGGER = LoggerFactory.getLogger("API_ACCESS_LOG");
	private static final Logger FALLBACK_LOGGER = LoggerFactory.getLogger(ApiLoggingFilter.class);
	private static final Set<String> SENSITIVE_HEADERS = Set.of(
			HttpHeaders.AUTHORIZATION.toLowerCase(Locale.ROOT),
			HttpHeaders.COOKIE.toLowerCase(Locale.ROOT),
			HttpHeaders.SET_COOKIE.toLowerCase(Locale.ROOT),
			"x-api-key"
	);

	private final ObjectMapper objectMapper;
	private final ObjectWriter prettyWriter;
	private final ApiLoggingProperties properties;

	public ApiLoggingFilter(ObjectMapper objectMapper, ApiLoggingProperties properties) {
		this.objectMapper = objectMapper;
		this.prettyWriter = objectMapper.writerWithDefaultPrettyPrinter();
		this.properties = properties;
	}

	@Override
	public int getOrder() {
		return Ordered.HIGHEST_PRECEDENCE + 10;
	}

	@Override
	protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
		if (!properties.isEnabled()) {
			return true;
		}
		String path = request.getRequestURI();
		return !properties.isIncludeHealth()
				&& path != null
				&& path.startsWith("/actuator/health");
	}

	@Override
	protected void doFilterInternal(
			@NonNull HttpServletRequest request,
			@NonNull HttpServletResponse response,
			@NonNull FilterChain filterChain
	) throws ServletException, IOException {
		boolean includePayload = properties.isIncludePayload();
		ContentCachingRequestWrapper requestWrapper = includePayload
				? (request instanceof ContentCachingRequestWrapper wrapper
						? wrapper
						: new ContentCachingRequestWrapper(request, properties.getMaxPayloadLength()))
				: null;
		ContentCachingResponseWrapper responseWrapper = includePayload
				? (response instanceof ContentCachingResponseWrapper wrapper
						? wrapper
						: new ContentCachingResponseWrapper(response))
				: null;

		HttpServletRequest targetRequest = requestWrapper != null ? requestWrapper : request;
		HttpServletResponse targetResponse = responseWrapper != null ? responseWrapper : response;

		long startNanos = System.nanoTime();
		try {
			filterChain.doFilter(targetRequest, targetResponse);
		} finally {
			long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
			try {
				logApiExchange(targetRequest, targetResponse, requestWrapper, responseWrapper, durationMs);
			} catch (Exception ex) {
				FALLBACK_LOGGER.warn("Failed to emit API access log", ex);
			} finally {
				if (responseWrapper != null) {
					responseWrapper.copyBodyToResponse();
				}
			}
		}
	}

	private void logApiExchange(
			HttpServletRequest request,
			HttpServletResponse response,
			ContentCachingRequestWrapper requestWrapper,
			ContentCachingResponseWrapper responseWrapper,
			long durationMs
	) throws JsonProcessingException {
		Map<String, Object> entry = new LinkedHashMap<>();
		entry.put("timestamp", Instant.now().toString());
		entry.put("type", "api_access");
		entry.put("method", request.getMethod());
		entry.put("path", request.getRequestURI());
		entry.put("query", request.getQueryString());
		entry.put("status", response.getStatus());
		entry.put("durationMs", durationMs);
		entry.put("userId", request.getAttribute(USER_ID_ATTRIBUTE));
		entry.put("clientIp", request.getRemoteAddr());

		if (properties.isIncludeHeaders()) {
			entry.put("requestHeaders", extractSanitizedHeaders(request));
		}
		if (properties.isIncludePayload() && requestWrapper != null && responseWrapper != null) {
			entry.put("requestBody", extractBody(requestWrapper.getContentAsByteArray(), requestWrapper.getCharacterEncoding()));
			entry.put("responseBody", extractBody(responseWrapper.getContentAsByteArray(), responseWrapper.getCharacterEncoding()));
		}

		String json = properties.isPrettyPrint()
				? prettyWriter.writeValueAsString(entry)
				: objectMapper.writeValueAsString(entry);
		API_LOGGER.info(json);
	}

	private Map<String, String> extractSanitizedHeaders(HttpServletRequest request) {
		Map<String, String> headers = new LinkedHashMap<>();
		for (String headerName : Collections.list(request.getHeaderNames())) {
			String value = request.getHeader(headerName);
			if (SENSITIVE_HEADERS.contains(headerName.toLowerCase(Locale.ROOT))) {
				headers.put(headerName, maskHeaderValue(value));
			} else {
				headers.put(headerName, value);
			}
		}
		return headers;
	}

	private String maskHeaderValue(String value) {
		if (!StringUtils.hasText(value)) {
			return "***";
		}
		if (value.regionMatches(true, 0, "Bearer ", 0, 7)) {
			return "Bearer ***";
		}
		return "***";
	}

	private Object extractBody(byte[] content, String characterEncoding) {
		if (content == null || content.length == 0) {
			return null;
		}
		Charset charset = resolveCharset(characterEncoding);
		String text = new String(content, charset).trim();
		if (text.isEmpty()) {
			return null;
		}
		int maxLen = properties.getMaxPayloadLength();
		if (maxLen > 0 && text.length() > maxLen) {
			return text.substring(0, maxLen) + "...[truncated]";
		}
		if (text.startsWith("{") || text.startsWith("[")) {
			try {
				return objectMapper.readTree(text);
			} catch (JsonProcessingException ignored) {
				// Fall back to raw string when body is malformed JSON.
			}
		}
		return text;
	}

	private Charset resolveCharset(String characterEncoding) {
		if (!StringUtils.hasText(characterEncoding)) {
			return StandardCharsets.UTF_8;
		}
		try {
			return Charset.forName(characterEncoding);
		} catch (Exception ignored) {
			return StandardCharsets.UTF_8;
		}
	}
}
