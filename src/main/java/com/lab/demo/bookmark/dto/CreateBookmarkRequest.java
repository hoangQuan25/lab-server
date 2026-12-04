package com.lab.demo.bookmark.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.lab.demo.bookmark.validation.ValidHttpUrl;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateBookmarkRequest(
		@NotBlank(message = "Title is required")
		@Size(max = 255, message = "Title must not exceed 255 characters")
		String title,

		@NotBlank(message = "URL is required")
		@Size(max = 2048, message = "URL must not exceed 2048 characters")
		@ValidHttpUrl
		String url,

		@Size(max = 50, message = "Tag must not exceed 50 characters")
		String tag,

		@JsonProperty("isFavorite")
		Boolean isFavorite
) {
}
