package com.lab.demo.calendar;

import com.lab.demo.calendar.dto.CalendarNoteResponse;
import com.lab.demo.calendar.dto.CreateCalendarNoteRequest;
import com.lab.demo.calendar.dto.UpdateCalendarNoteRequest;
import com.lab.demo.config.AuthenticatedUserResolver;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/calendar/notes")
@RequiredArgsConstructor
public class CalendarNoteController {

	private final CalendarNoteService calendarNoteService;

	@GetMapping
	public ResponseEntity<List<CalendarNoteResponse>> listNotes(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam int year,
			@RequestParam(required = false) Integer month
	) {
		String userId = AuthenticatedUserResolver.extractUserId(jwt);
		return ResponseEntity.ok(calendarNoteService.listNotes(userId, year, month));
	}

	@PostMapping
	public ResponseEntity<CalendarNoteResponse> createNote(
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody CreateCalendarNoteRequest request
	) {
		String userId = AuthenticatedUserResolver.extractUserId(jwt);
		CalendarNoteResponse created = calendarNoteService.createNote(userId, request);
		URI location = ServletUriComponentsBuilder.fromCurrentRequest()
				.path("/{id}")
				.buildAndExpand(created.id())
				.toUri();
		return ResponseEntity.created(location).body(created);
	}

	@PutMapping("/{id}")
	public ResponseEntity<CalendarNoteResponse> updateNote(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable Long id,
			@Valid @RequestBody UpdateCalendarNoteRequest request
	) {
		String userId = AuthenticatedUserResolver.extractUserId(jwt);
		return ResponseEntity.ok(calendarNoteService.updateNote(userId, id, request));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteNote(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable Long id
	) {
		String userId = AuthenticatedUserResolver.extractUserId(jwt);
		calendarNoteService.deleteNote(userId, id);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/countdowns")
	public ResponseEntity<List<CalendarNoteResponse>> listCountdowns(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(required = false) LocalDate today
	) {
		String userId = AuthenticatedUserResolver.extractUserId(jwt);
		return ResponseEntity.ok(calendarNoteService.listCountdowns(userId, today));
	}

	@PostMapping("/{id}/countdown")
	public ResponseEntity<CalendarNoteResponse> addCountdown(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable Long id,
			@RequestParam(required = false) LocalDate today
	) {
		String userId = AuthenticatedUserResolver.extractUserId(jwt);
		return ResponseEntity.ok(calendarNoteService.addCountdown(userId, id, today));
	}

	@DeleteMapping("/{id}/countdown")
	public ResponseEntity<Void> removeCountdown(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable Long id
	) {
		String userId = AuthenticatedUserResolver.extractUserId(jwt);
		calendarNoteService.removeCountdown(userId, id);
		return ResponseEntity.noContent().build();
	}
}
