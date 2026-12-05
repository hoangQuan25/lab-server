package com.lab.demo.bookmark.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.lab.demo.bookmark.validation.ValidHttpUrl;
import com.lab.demo.bookmark.validation.ValidTags;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateBookmarkRequest(
		@Size(max = 255, message = "Title must not exceed 255 characters")
		String title,

		@Size(max = 2048, message = "URL must not exceed 2048 characters")
		@ValidHttpUrl
		String url,

		@ValidTags
		List<String> tags,

		@JsonProperty("isFavorite")
		Boolean isFavorite
) {
}
