package com.lab.demo.bookmark.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.net.URI;
import java.net.URISyntaxException;

public class HttpUrlValidator implements ConstraintValidator<ValidHttpUrl, String> {

	@Override
	public boolean isValid(String value, ConstraintValidatorContext context) {
		if (value == null) {
			return true;
		}
		String trimmed = value.trim();
		if (trimmed.isEmpty()) {
			return false;
		}
		try {
			URI uri = new URI(trimmed);
			String scheme = uri.getScheme();
			String host = uri.getHost();
			return scheme != null
					&& ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
					&& host != null
					&& !host.isBlank();
		} catch (URISyntaxException ex) {
			return false;
		}
	}
}
