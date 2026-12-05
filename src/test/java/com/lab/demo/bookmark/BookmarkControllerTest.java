package com.lab.demo.bookmark;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class BookmarkControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private BookmarkRepository bookmarkRepository;

	@BeforeEach
	void setUp() {
		bookmarkRepository.deleteAll();
	}

	@Test
	@SuppressWarnings("null")
	void healthEndpointIsPublic() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status", is("UP")));
	}

	@Test
	@SuppressWarnings("null")
	void bookmarksEndpointRejectsUnauthenticatedRequestsWithJson401() throws Exception {
		mockMvc.perform(get("/api/v1/bookmarks"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status", is(401)))
				.andExpect(jsonPath("$.error", is("Unauthorized")));
	}

	@Test
	@SuppressWarnings("null")
	void createAndListBookmarksWithFiltersAndUserIsolation() throws Exception {
		String userA = "user-a-sub";
		String userB = "user-b-sub";

		mockMvc.perform(post("/api/v1/bookmarks")
						.with(jwt().jwt(builder -> builder.subject(userA)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of(
								"title", "Spring Cloud AWS Docs",
								"url", "https://docs.awspring.io/spring-cloud-aws/",
								"tag", "java",
								"isFavorite", false
						))))
				.andExpect(status().isCreated())
				.andExpect(header().string("Location", containsString("/api/v1/bookmarks/")))
				.andExpect(jsonPath("$.id", notNullValue()))
				.andExpect(jsonPath("$.title", is("Spring Cloud AWS Docs")))
				.andExpect(jsonPath("$.tag", is("java")))
				.andExpect(jsonPath("$.isFavorite", is(false)))
				.andExpect(jsonPath("$.createdAt", notNullValue()))
				.andExpect(jsonPath("$.updatedAt", notNullValue()));

		mockMvc.perform(post("/api/v1/bookmarks")
						.with(jwt().jwt(builder -> builder.subject(userA)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of(
								"title", "AWS ECS Fargate Documentation",
								"url", "https://docs.aws.amazon.com/AmazonECS/latest/developerguide/",
								"tag", "aws",
								"isFavorite", true
						))))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/bookmarks")
						.with(jwt().jwt(builder -> builder.subject(userB)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of(
								"title", "User B Secret Bookmark",
								"url", "https://example.com/private",
								"tag", "aws",
								"isFavorite", true
						))))
				.andExpect(status().isCreated());

		// User A sees only their 2 bookmarks, newest first
		mockMvc.perform(get("/api/v1/bookmarks")
						.with(jwt().jwt(builder -> builder.subject(userA))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].title", is("AWS ECS Fargate Documentation")))
				.andExpect(jsonPath("$[1].title", is("Spring Cloud AWS Docs")));

		// Filtering by tag and favorite
		mockMvc.perform(get("/api/v1/bookmarks")
						.param("tag", "aws")
						.param("favorite", "true")
						.with(jwt().jwt(builder -> builder.subject(userA))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].title", is("AWS ECS Fargate Documentation")));

		// User B sees only their own bookmark
		mockMvc.perform(get("/api/v1/bookmarks")
						.with(jwt().jwt(builder -> builder.subject(userB))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].title", is("User B Secret Bookmark")));
	}

	@Test
	@SuppressWarnings("null")
	void createBookmarkRejectsInvalidPayload() throws Exception {
		mockMvc.perform(post("/api/v1/bookmarks")
						.with(jwt().jwt(builder -> builder.subject("user-1")))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of(
								"title", "   ",
								"url", "ftp://invalid-scheme.example.com"
						))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status", is(400)))
				.andExpect(jsonPath("$.fieldErrors.title", notNullValue()))
				.andExpect(jsonPath("$.fieldErrors.url", notNullValue()));
	}

	@Test
	@SuppressWarnings("null")
	void updateAndDeleteBookmarkRespectOwnership() throws Exception {
		Bookmark bookmark = new Bookmark();
		bookmark.setUserId("owner-sub");
		bookmark.setTitle("Original Title");
		bookmark.setUrl("https://example.com/original");
		bookmark.setTag("docs");
		bookmark.setFavorite(false);
		Bookmark saved = bookmarkRepository.save(bookmark);

		// Another user cannot update or delete
		mockMvc.perform(put("/api/v1/bookmarks/{id}", saved.getId())
						.with(jwt().jwt(builder -> builder.subject("other-sub")))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of("isFavorite", true))))
				.andExpect(status().isNotFound());

		mockMvc.perform(delete("/api/v1/bookmarks/{id}", saved.getId())
						.with(jwt().jwt(builder -> builder.subject("other-sub"))))
				.andExpect(status().isNotFound());

		// Owner can update fields and clear tag
		mockMvc.perform(put("/api/v1/bookmarks/{id}", saved.getId())
						.with(jwt().jwt(builder -> builder.subject("owner-sub")))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of(
								"title", "Updated Title",
								"url", "https://example.com/updated",
								"tag", "   ",
								"isFavorite", true
						))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title", is("Updated Title")))
				.andExpect(jsonPath("$.url", is("https://example.com/updated")))
				.andExpect(jsonPath("$.tag", nullValue()))
				.andExpect(jsonPath("$.isFavorite", is(true)));

		// Owner cannot update with blank title
		mockMvc.perform(put("/api/v1/bookmarks/{id}", saved.getId())
						.with(jwt().jwt(builder -> builder.subject("owner-sub")))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of("title", "   "))))
				.andExpect(status().isBadRequest());

		// Owner can delete
		mockMvc.perform(delete("/api/v1/bookmarks/{id}", saved.getId())
						.with(jwt().jwt(builder -> builder.subject("owner-sub"))))
				.andExpect(status().isNoContent());

		// Deleting again returns 404
		mockMvc.perform(delete("/api/v1/bookmarks/{id}", saved.getId())
						.with(jwt().jwt(builder -> builder.subject("owner-sub"))))
				.andExpect(status().isNotFound());
	}

	@Test
	@SuppressWarnings("null")
	void corsPreflightAllowsConfiguredOriginsAndRejectsUnknownOrigins() throws Exception {
		mockMvc.perform(options("/api/v1/bookmarks")
						.header("Origin", "https://dev.mybookmark.com")
						.header("Access-Control-Request-Method", "POST")
						.header("Access-Control-Request-Headers", "Authorization,Content-Type"))
				.andExpect(status().isOk())
				.andExpect(header().string("Access-Control-Allow-Origin", "https://dev.mybookmark.com"));

		mockMvc.perform(options("/api/v1/bookmarks")
						.header("Origin", "https://evil.example.com")
						.header("Access-Control-Request-Method", "POST"))
				.andExpect(status().isForbidden());
	}

	@Test
	@SuppressWarnings("null")
	void apiRequestsEmitStructuredJsonLogsWithMaskedSecretsAndSkipHealth(CapturedOutput output) throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk());

		assertThat(output.getOut()).doesNotContain("\"/actuator/health\"");

		mockMvc.perform(post("/api/v1/bookmarks")
						.with(jwt().jwt(builder -> builder.subject("logged-user-sub")))
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(Map.of(
								"title", "Logged Bookmark",
								"url", "https://example.com/logged",
								"tag", "logs",
								"isFavorite", true
						))))
				.andExpect(status().isCreated());

		String createdLogLine = output.getOut().lines()
				.filter(line -> line.contains("\"type\":\"api_access\"")
						&& line.contains("\"status\":201")
						&& line.contains("Logged Bookmark"))
				.reduce((first, second) -> second)
				.orElseThrow();

		JsonNode createdLog = objectMapper.readTree(createdLogLine);
		assertThat(createdLog.get("method").asText()).isEqualTo("POST");
		assertThat(createdLog.get("path").asText()).isEqualTo("/api/v1/bookmarks");
		assertThat(createdLog.get("status").asInt()).isEqualTo(201);
		assertThat(createdLog.get("userId").asText()).isEqualTo("logged-user-sub");
		assertThat(createdLog.get("requestBody").get("title").asText()).isEqualTo("Logged Bookmark");
		assertThat(createdLog.get("responseBody").get("id").asLong()).isPositive();

		mockMvc.perform(get("/api/v1/bookmarks")
						.header("Authorization", "Bearer secret-jwt-token-value"))
				.andExpect(status().isUnauthorized());

		String unauthorizedLogLine = output.getOut().lines()
				.filter(line -> line.contains("\"type\":\"api_access\"")
						&& line.contains("\"method\":\"GET\"")
						&& line.contains("\"status\":401"))
				.reduce((first, second) -> second)
				.orElseThrow();

		JsonNode unauthorizedLog = objectMapper.readTree(unauthorizedLogLine);
		assertThat(unauthorizedLog.get("requestHeaders").get("Authorization").asText()).isEqualTo("Bearer ***");
		assertThat(unauthorizedLogLine).doesNotContain("secret-jwt-token-value");
		assertThat(unauthorizedLog.get("responseBody").get("error").asText()).isEqualTo("Unauthorized");
	}
}
