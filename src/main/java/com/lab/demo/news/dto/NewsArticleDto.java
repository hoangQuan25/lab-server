package com.lab.demo.news.dto;

import java.time.Instant;

public record NewsArticleDto(
		String title,
		String link,
		String source,
		Instant pubDate
) {
}
