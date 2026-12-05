package com.lab.demo.bookmark.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.lab.demo.bookmark.Bookmark;

import java.time.Instant;
import java.util.List;

public record BookmarkResponse(
		Long id,
		String title,
		String url,
		List<String> tags,
		@JsonProperty("isFavorite") boolean isFavorite,
		Instant createdAt,
		Instant updatedAt
) {
	public static BookmarkResponse from(Bookmark bookmark) {
		List<String> sortedTags = bookmark.getTags() == null
				? List.of()
				: bookmark.getTags().stream().sorted().toList();
		return new BookmarkResponse(
				bookmark.getId(),
				bookmark.getTitle(),
				bookmark.getUrl(),
				sortedTags,
				bookmark.isFavorite(),
				bookmark.getCreatedAt(),
				bookmark.getUpdatedAt()
		);
	}
}
