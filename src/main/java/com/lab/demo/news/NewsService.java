package com.lab.demo.news;

import com.lab.demo.news.dto.NewsArticleDto;
import com.lab.demo.news.dto.NewsFeedResponse;
import com.lab.demo.news.dto.NewsTopicDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class NewsService {

	private static final int MIN_LIMIT = 1;
	private static final int MAX_LIMIT = 30;

	private final NewsProperties newsProperties;
	private final NewsCacheService newsCacheService;

	public NewsFeedResponse getNews(String rawTopic, int limit, boolean random) {
		if (limit < MIN_LIMIT || limit > MAX_LIMIT) {
			throw new IllegalArgumentException("Limit must be between " + MIN_LIMIT + " and " + MAX_LIMIT);
		}

		Map<String, NewsProperties.TopicConfig> configuredTopics = newsProperties.getTopics();
		if (configuredTopics == null || configuredTopics.isEmpty()) {
			throw new IllegalStateException("No news topics configured");
		}

		String topicKey = resolveTopicKey(rawTopic, configuredTopics);
		NewsProperties.TopicConfig topicConfig = configuredTopics.get(topicKey);
		if (topicConfig == null) {
			throw new IllegalArgumentException("Unsupported news topic: " + rawTopic);
		}

		NewsCacheService.CachedTopicPool pool = newsCacheService.getTopicPool(topicKey, topicConfig);
		List<NewsArticleDto> selected = selectArticles(pool.articles(), limit, random);

		List<NewsTopicDto> topicDtos = configuredTopics.entrySet().stream()
				.map(entry -> new NewsTopicDto(
						entry.getKey(),
						StringUtils.hasText(entry.getValue().getLabel())
								? entry.getValue().getLabel()
								: entry.getKey()
				))
				.toList();

		String topicLabel = StringUtils.hasText(topicConfig.getLabel())
				? topicConfig.getLabel()
				: topicKey;

		return new NewsFeedResponse(
				topicKey,
				topicLabel,
				topicDtos,
				selected,
				pool.fetchedAt()
		);
	}

	private String resolveTopicKey(String rawTopic, Map<String, NewsProperties.TopicConfig> configuredTopics) {
		if (!StringUtils.hasText(rawTopic)) {
			return configuredTopics.keySet().iterator().next();
		}
		return rawTopic.trim().toLowerCase(Locale.ROOT);
	}

	private List<NewsArticleDto> selectArticles(List<NewsArticleDto> pool, int limit, boolean random) {
		if (pool.isEmpty()) {
			return List.of();
		}
		List<NewsArticleDto> copy = new ArrayList<>(pool);
		if (random) {
			Collections.shuffle(copy);
		}
		return copy.stream().limit(limit).toList();
	}
}
