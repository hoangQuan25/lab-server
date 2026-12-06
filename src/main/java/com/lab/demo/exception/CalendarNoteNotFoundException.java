package com.lab.demo.exception;

public class CalendarNoteNotFoundException extends RuntimeException {

	public CalendarNoteNotFoundException(Long id) {
		super("Calendar note not found: " + id);
	}
}
