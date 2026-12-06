package com.lab.demo.calendar.dto;

import com.lab.demo.calendar.CalendarCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateCalendarNoteRequest(
		@NotBlank(message = "Title is required")
		@Size(max = 255, message = "Title must not exceed 255 characters")
		String title,

		@Size(max = 2000, message = "Description must not exceed 2000 characters")
		String description,

		@NotNull(message = "Start date is required")
		LocalDate startDate,

		LocalDate endDate,

		@NotNull(message = "Category is required")
		CalendarCategory category,

		@Pattern(
				regexp = "^(#[0-9A-Fa-f]{6})?$",
				message = "Color must be a 6-digit hex code like #ef4444"
		)
		String color
) {
}
