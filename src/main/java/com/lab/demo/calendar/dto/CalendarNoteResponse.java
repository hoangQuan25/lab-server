package com.lab.demo.calendar.dto;

import com.lab.demo.calendar.CalendarCategory;
import com.lab.demo.calendar.CalendarNote;

import java.time.Instant;
import java.time.LocalDate;

public record CalendarNoteResponse(
		Long id,
		String title,
		String description,
		LocalDate startDate,
		LocalDate endDate,
		CalendarCategory category,
		String color,
		boolean isCountdown,
		Instant createdAt,
		Instant updatedAt
) {
	public static CalendarNoteResponse from(CalendarNote note) {
		return new CalendarNoteResponse(
				note.getId(),
				note.getTitle(),
				note.getDescription(),
				note.getStartDate(),
				note.getEndDate(),
				note.getCategory(),
				note.getColor(),
				note.isCountdown(),
				note.getCreatedAt(),
				note.getUpdatedAt()
		);
	}
}
