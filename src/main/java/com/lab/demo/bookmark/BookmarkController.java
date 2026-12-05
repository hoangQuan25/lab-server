package com.lab.demo.bookmark;

import com.lab.demo.bookmark.dto.BookmarkResponse;
import com.lab.demo.bookmark.dto.CreateBookmarkRequest;
import com.lab.demo.bookmark.dto.UpdateBookmarkRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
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
import java.util.List;

@RestController
@RequestMapping("/api/v1/bookmarks")
@RequiredArgsConstructor
public class BookmarkController {

	private final BookmarkService bookmarkService;

	@GetMapping
	public ResponseEntity<List<BookmarkResponse>> listBookmarks(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(required = false) List<String> tags,
			@RequestParam(required = false) Boolean favorite
	) {
		String userId = extractUserId(jwt);
		return ResponseEntity.ok(bookmarkService.listBookmarks(userId, tags, favorite));
	}

	@PostMapping
	public ResponseEntity<BookmarkResponse> createBookmark(
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody CreateBookmarkRequest request
	) {
		String userId = extractUserId(jwt);
		BookmarkResponse created = bookmarkService.createBookmark(userId, request);
		URI location = ServletUriComponentsBuilder.fromCurrentRequest()
				.path("/{id}")
				.buildAndExpand(created.id())
				.toUri();
		return ResponseEntity.created(location).body(created);
	}

	@PutMapping("/{id}")
	public ResponseEntity<BookmarkResponse> updateBookmark(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable Long id,
			@Valid @RequestBody UpdateBookmarkRequest request
	) {
		String userId = extractUserId(jwt);
		return ResponseEntity.ok(bookmarkService.updateBookmark(userId, id, request));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteBookmark(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable Long id
	) {
		String userId = extractUserId(jwt);
		bookmarkService.deleteBookmark(userId, id);
		return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
	}

	private String extractUserId(Jwt jwt) {
		if (jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank()) {
			throw new AuthenticationCredentialsNotFoundException("Missing subject claim in JWT");
		}
		return jwt.getSubject();
	}
}
