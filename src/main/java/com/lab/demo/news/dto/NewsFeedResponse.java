package com.lab.demo.news.dto;

import java.time.Instant;
import java.util.List;

public record NewsFeedResponse(
		String topic,
		String topicLabel,
		List<NewsTopicDto> topics,
		List<NewsArticleDto> articles,
		Instant fetchedAt
) {
}
