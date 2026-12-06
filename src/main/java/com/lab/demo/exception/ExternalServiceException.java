package com.lab.demo.exception;

/**
 * Thrown when an upstream external API (e.g., Open-Meteo) fails or returns invalid data.
 */
public class ExternalServiceException extends RuntimeException {

	public ExternalServiceException(String message) {
		super(message);
	}

	public ExternalServiceException(String message, Throwable cause) {
		super(message, cause);
	}
}
