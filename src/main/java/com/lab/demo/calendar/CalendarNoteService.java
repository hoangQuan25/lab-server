package com.lab.demo.calendar;

import com.lab.demo.calendar.dto.CalendarNoteResponse;
import com.lab.demo.calendar.dto.CreateCalendarNoteRequest;
import com.lab.demo.calendar.dto.UpdateCalendarNoteRequest;
import com.lab.demo.exception.CalendarNoteNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class CalendarNoteService {

	public static final int MAX_NOTES_PER_DAY = 4;
	public static final int MAX_COUNTDOWNS = 3;
	private static final int MIN_YEAR = 1900;
	private static final int MAX_YEAR = 2100;

	private final CalendarNoteRepository calendarNoteRepository;

	@Transactional(readOnly = true)
	public List<CalendarNoteResponse> listNotes(String userId, int year, Integer month) {
		if (year < MIN_YEAR || year > MAX_YEAR) {
			throw new IllegalArgumentException("Year must be between " + MIN_YEAR + " and " + MAX_YEAR);
		}
		if (month != null && (month < 1 || month > 12)) {
			throw new IllegalArgumentException("Month must be between 1 and 12");
		}

		LocalDate rangeStart;
		LocalDate rangeEnd;
		if (month != null) {
			YearMonth yearMonth = YearMonth.of(year, month);
			rangeStart = yearMonth.atDay(1);
			rangeEnd = yearMonth.atEndOfMonth();
		} else {
			rangeStart = LocalDate.of(year, 1, 1);
			rangeEnd = LocalDate.of(year, 12, 31);
		}

		return calendarNoteRepository.findOverlappingNotes(userId, rangeStart, rangeEnd)
				.stream()
				.map(CalendarNoteResponse::from)
				.toList();
	}

	@Transactional
	public CalendarNoteResponse createNote(String userId, CreateCalendarNoteRequest request) {
		LocalDate startDate = request.startDate();
		LocalDate normalizedEndDate = normalizeEndDate(startDate, request.endDate());
		validateMaxNotesPerDay(userId, null, startDate, normalizedEndDate);

		CalendarNote note = new CalendarNote();
		note.setUserId(userId);
		note.setTitle(request.title().trim());
		note.setDescription(normalizeOptionalText(request.description()));
		note.setStartDate(startDate);
		note.setEndDate(normalizedEndDate);
		note.setCategory(request.category());
		note.setColor(normalizeColor(request.color()));

		CalendarNote saved = calendarNoteRepository.save(note);
		return CalendarNoteResponse.from(saved);
	}

	@Transactional
	public CalendarNoteResponse updateNote(String userId, Long id, UpdateCalendarNoteRequest request) {
		CalendarNote note = findOwnedNote(userId, id);

		if (request.title() != null) {
			String trimmedTitle = request.title().trim();
			if (trimmedTitle.isEmpty()) {
				throw new IllegalArgumentException("Title must not be blank");
			}
			note.setTitle(trimmedTitle);
		}

		if (request.description() != null) {
			note.setDescription(normalizeOptionalText(request.description()));
		}

		LocalDate nextStartDate = request.startDate() != null ? request.startDate() : note.getStartDate();
		LocalDate nextEndDate;
		if (Boolean.TRUE.equals(request.clearEndDate())) {
			nextEndDate = null;
		} else if (request.endDate() != null) {
			nextEndDate = request.endDate();
		} else {
			nextEndDate = note.getEndDate();
		}

		LocalDate normalizedEndDate = normalizeEndDate(nextStartDate, nextEndDate);
		validateMaxNotesPerDay(userId, id, nextStartDate, normalizedEndDate);

		note.setStartDate(nextStartDate);
		note.setEndDate(normalizedEndDate);

		if (request.category() != null) {
			note.setCategory(request.category());
		}

		if (Boolean.TRUE.equals(request.clearColor())) {
			note.setColor(null);
		} else if (request.color() != null) {
			note.setColor(normalizeColor(request.color()));
		}

		CalendarNote saved = calendarNoteRepository.save(note);
		return CalendarNoteResponse.from(saved);
	}

	@Transactional
	public void deleteNote(String userId, Long id) {
		CalendarNote note = findOwnedNote(userId, id);
		if (note != null) {
			calendarNoteRepository.delete(note);
		}
	}

	@Transactional
	public List<CalendarNoteResponse> listCountdowns(String userId, LocalDate today) {
		LocalDate effectiveToday = today != null ? today : LocalDate.now();
		calendarNoteRepository.clearExpiredCountdowns(userId, effectiveToday);
		return calendarNoteRepository.findByUserIdAndCountdownTrueOrderByStartDateAscIdAsc(userId)
				.stream()
				.map(CalendarNoteResponse::from)
				.toList();
	}

	@Transactional
	public CalendarNoteResponse addCountdown(String userId, Long id, LocalDate today) {
		LocalDate effectiveToday = today != null ? today : LocalDate.now();
		CalendarNote note = findOwnedNote(userId, id);
		calendarNoteRepository.clearExpiredCountdowns(userId, effectiveToday);

		if (note.getStartDate().isBefore(effectiveToday)) {
			throw new IllegalArgumentException("Sự kiện này đã qua, không thể thêm bộ đếm ngược.");
		}
		if (note.isCountdown()) {
			return CalendarNoteResponse.from(note);
		}

		long activeCount = calendarNoteRepository.countByUserIdAndCountdownTrueAndStartDateGreaterThanEqual(
				userId,
				effectiveToday
		);
		if (activeCount >= MAX_COUNTDOWNS) {
			throw new IllegalArgumentException(
					"Đã đạt tối đa " + MAX_COUNTDOWNS + " bộ đếm ngược. Hãy xóa bớt trước khi thêm mới."
			);
		}

		note.setCountdown(true);
		return CalendarNoteResponse.from(calendarNoteRepository.save(note));
	}

	@Transactional
	public void removeCountdown(String userId, Long id) {
		CalendarNote note = findOwnedNote(userId, id);
		if (note.isCountdown()) {
			note.setCountdown(false);
			calendarNoteRepository.save(note);
		}
	}

	@NonNull
	private CalendarNote findOwnedNote(String userId, Long id) {
		return Objects.requireNonNull(
				calendarNoteRepository.findByIdAndUserId(id, userId)
						.orElseThrow(() -> new CalendarNoteNotFoundException(id))
		);
	}

	private LocalDate normalizeEndDate(LocalDate startDate, LocalDate endDate) {
		if (endDate == null) {
			return null;
		}
		if (endDate.isBefore(startDate)) {
			throw new IllegalArgumentException("End date must not be before start date");
		}
		return endDate.equals(startDate) ? null : endDate;
	}

	private String normalizeOptionalText(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}

	private String normalizeColor(String value) {
		String trimmed = normalizeOptionalText(value);
		return trimmed == null ? null : trimmed.toLowerCase(Locale.ROOT);
	}

	private void validateMaxNotesPerDay(
			String userId,
			Long excludeNoteId,
			LocalDate startDate,
			LocalDate normalizedEndDate
	) {
		LocalDate effectiveEnd = normalizedEndDate != null ? normalizedEndDate : startDate;
		List<CalendarNote> overlapping = calendarNoteRepository.findOverlappingNotes(
				userId,
				startDate,
				effectiveEnd
		);

		record BoundaryEvent(LocalDate date, int delta) {
		}

		List<BoundaryEvent> events = new ArrayList<>();
		for (CalendarNote existing : overlapping) {
			if (excludeNoteId != null && excludeNoteId.equals(existing.getId())) {
				continue;
			}
			LocalDate existingStart = existing.getStartDate().isBefore(startDate) ? startDate : existing.getStartDate();
			LocalDate rawExistingEnd = existing.getEndDate() != null ? existing.getEndDate() : existing.getStartDate();
			LocalDate existingEnd = rawExistingEnd.isAfter(effectiveEnd) ? effectiveEnd : rawExistingEnd;

			events.add(new BoundaryEvent(existingStart, 1));
			events.add(new BoundaryEvent(existingEnd.plusDays(1), -1));
		}

		if (events.isEmpty()) {
			return;
		}

		// Process removals (-1) before additions (+1) on the same boundary date.
		events.sort((left, right) -> {
			int dateCmp = left.date().compareTo(right.date());
			return dateCmp != 0 ? dateCmp : Integer.compare(left.delta(), right.delta());
		});

		int activeCount = 0;
		for (BoundaryEvent event : events) {
			activeCount += event.delta();
			if (activeCount >= MAX_NOTES_PER_DAY) {
				throw new IllegalArgumentException(
						"Mỗi ngày chỉ được phép có tối đa " + MAX_NOTES_PER_DAY + " ghi chú"
				);
			}
		}
	}
}
