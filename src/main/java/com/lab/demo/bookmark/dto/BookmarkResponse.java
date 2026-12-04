package com.lab.demo.bookmark.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.lab.demo.bookmark.Bookmark;

import java.time.Instant;

public record BookmarkResponse(
		Long id,
		String title,
		String url,
		String tag,
		@JsonProperty("isFavorite") boolean isFavorite,
		Instant createdAt,
		Instant updatedAt
) {
	public static BookmarkResponse from(Bookmark bookmark) {
		return new BookmarkResponse(
				bookmark.getId(),
				bookmark.getTitle(),
				bookmark.getUrl(),
				bookmark.getTag(),
				bookmark.isFavorite(),
				bookmark.getCreatedAt(),
				bookmark.getUpdatedAt()
		);
	}
}
