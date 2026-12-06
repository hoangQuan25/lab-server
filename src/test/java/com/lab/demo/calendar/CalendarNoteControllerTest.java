package com.lab.demo.calendar;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@SuppressWarnings("null")
class CalendarNoteControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private CalendarNoteRepository calendarNoteRepository;

	@BeforeEach
	void setUp() {
		calendarNoteRepository.deleteAll();
	}

	@Test
	void healthEndpointIsPublic() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status", is("UP")));
	}

	@Test
	void calendarEndpointRejectsUnauthenticatedRequestsWithJson401() throws Exception {
		mockMvc.perform(get("/api/v1/calendar/notes").param("year", "2026"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status", is(401)))
				.andExpect(jsonPath("$.error", is("Unauthorized")));
	}

	@Test
	void createListOverlappingUpdateAndDeleteWithUserIsolation() throws Exception {
		String userA = "user-a-sub";
		String userB = "user-b-sub";

		// Cross-month event: Nov 28 -> Dec 3
		String crossMonthJson = mockMvc.perform(post("/api/v1/calendar/notes")
						.with(jwt().jwt(b -> b.subject(userA)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of(
								"title", "  Trip to Kyoto  ",
								"description", "Autumn foliage trip",
								"startDate", "2026-11-28",
								"endDate", "2026-12-03",
								"category", "TRAVEL"
						))))
				.andExpect(status().isCreated())
				.andExpect(header().string("Location", containsString("/api/v1/calendar/notes/")))
				.andExpect(jsonPath("$.title", is("Trip to Kyoto")))
				.andExpect(jsonPath("$.startDate", is("2026-11-28")))
				.andExpect(jsonPath("$.endDate", is("2026-12-03")))
				.andExpect(jsonPath("$.category", is("TRAVEL")))
				.andReturn().getResponse().getContentAsString();

		long noteId = objectMapper.readTree(crossMonthJson).get("id").asLong();

		// Single-day holiday in Dec (endDate == startDate normalizes to null)
		mockMvc.perform(post("/api/v1/calendar/notes")
						.with(jwt().jwt(b -> b.subject(userA)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of(
								"title", "Christmas",
								"startDate", "2026-12-25",
								"endDate", "2026-12-25",
								"category", "HOLIDAY",
								"color", "#EF4444"
						))))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.endDate", nullValue()))
				.andExpect(jsonPath("$.color", is("#ef4444")));

		// User B note should never appear for User A
		mockMvc.perform(post("/api/v1/calendar/notes")
						.with(jwt().jwt(b -> b.subject(userB)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of(
								"title", "User B Secret",
								"startDate", "2026-12-10",
								"category", "PERSONAL"
						))))
				.andExpect(status().isCreated());

		// Query Dec 2026 -> includes Nov 28..Dec 3 overlap AND Dec 25
		mockMvc.perform(get("/api/v1/calendar/notes")
						.param("year", "2026")
						.param("month", "12")
						.with(jwt().jwt(b -> b.subject(userA))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[*].title", contains("Trip to Kyoto", "Christmas")));

		// Query full year 2026
		mockMvc.perform(get("/api/v1/calendar/notes")
						.param("year", "2026")
						.with(jwt().jwt(b -> b.subject(userA))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)));

		// User B cannot update or delete User A's note -> 404
		mockMvc.perform(put("/api/v1/calendar/notes/" + noteId)
						.with(jwt().jwt(b -> b.subject(userB)))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"title\":\"Hacked\"}"))
				.andExpect(status().isNotFound());

		mockMvc.perform(delete("/api/v1/calendar/notes/" + noteId)
						.with(jwt().jwt(b -> b.subject(userB))))
				.andExpect(status().isNotFound());

		// User A updates note and clears endDate
		mockMvc.perform(put("/api/v1/calendar/notes/" + noteId)
						.with(jwt().jwt(b -> b.subject(userA)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of(
								"title", "Kyoto Day Trip",
								"clearEndDate", true,
								"category", "IMPORTANT"
						))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title", is("Kyoto Day Trip")))
				.andExpect(jsonPath("$.endDate", nullValue()))
				.andExpect(jsonPath("$.category", is("IMPORTANT")));

		// User A deletes note
		mockMvc.perform(delete("/api/v1/calendar/notes/" + noteId)
						.with(jwt().jwt(b -> b.subject(userA))))
				.andExpect(status().isNoContent());
	}

	@Test
	void rejectsInvalidDatesAndPayload() throws Exception {
		mockMvc.perform(post("/api/v1/calendar/notes")
						.with(jwt().jwt(b -> b.subject("user-1")))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of(
								"title", "Bad range",
								"startDate", "2026-12-15",
								"endDate", "2026-12-10",
								"category", "PERSONAL"
						))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status", is(400)))
				.andExpect(jsonPath("$.timestamp", notNullValue()));

		mockMvc.perform(post("/api/v1/calendar/notes")
						.with(jwt().jwt(b -> b.subject("user-1")))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of(
								"title", "",
								"startDate", "2026-12-15",
								"category", "PERSONAL",
								"color", "red"
						))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors.title", notNullValue()))
				.andExpect(jsonPath("$.fieldErrors.color", notNullValue()));
	}

	@Test
	void enforcesMaximumFourNotesPerDay() throws Exception {
		String userId = "user-limit";
		for (int i = 1; i <= 4; i++) {
			mockMvc.perform(post("/api/v1/calendar/notes")
							.with(jwt().jwt(b -> b.subject(userId)))
							.contentType(MediaType.APPLICATION_JSON)
							.content(objectMapper.writeValueAsString(Map.of(
									"title", "Note " + i,
									"startDate", "2027-01-11",
									"category", "PERSONAL"
							))))
					.andExpect(status().isCreated());
		}

		// 5th overlapping note on 2027-01-11 must be rejected with 400
		mockMvc.perform(post("/api/v1/calendar/notes")
						.with(jwt().jwt(b -> b.subject(userId)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of(
								"title", "Note 5",
								"startDate", "2027-01-10",
								"endDate", "2027-01-12",
								"category", "IMPORTANT"
						))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status", is(400)));
	}
}
