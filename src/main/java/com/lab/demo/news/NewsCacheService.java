package com.lab.demo.news;

import com.lab.demo.config.CacheConfig;
import com.lab.demo.news.dto.NewsArticleDto;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
@RequiredArgsConstructor
public class NewsCacheService {

	private final RssFeedGateway rssFeedGateway;
	private final NewsProperties newsProperties;

	@Cacheable(
			cacheNames = CacheConfig.NEWS_FEEDS_CACHE,
			key = "#topicKey",
			unless = "#result == null || #result.articles().isEmpty()"
	)
	public CachedTopicPool getTopicPool(String topicKey, NewsProperties.TopicConfig topicConfig) {
		List<NewsProperties.FeedSource> feeds = topicConfig != null ? topicConfig.getFeeds() : null;
		if (feeds == null || feeds.isEmpty()) {
			return new CachedTopicPool(List.of(), Instant.now());
		}

		List<NewsArticleDto> merged = new ArrayList<>();
		try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
			List<CompletableFuture<List<NewsArticleDto>>> futures = feeds.stream()
					.map(feed -> CompletableFuture.supplyAsync(() -> rssFeedGateway.fetchFeed(feed), executor))
					.toList();

			for (CompletableFuture<List<NewsArticleDto>> future : futures) {
				List<NewsArticleDto> batch = future.join();
				if (batch != null) {
					merged.addAll(batch);
				}
			}
		}

		Map<String, NewsArticleDto> deduplicated = new LinkedHashMap<>();
		for (NewsArticleDto article : merged) {
			if (article != null && article.link() != null) {
				deduplicated.putIfAbsent(article.link(), article);
			}
		}

		int poolLimit = Math.max(10, newsProperties.getPoolSizePerTopic());
		Comparator<NewsArticleDto> byPubDateDescNullsLast = (a, b) -> {
			Instant left = a != null ? a.pubDate() : null;
			Instant right = b != null ? b.pubDate() : null;
			if (left == null && right == null) {
				return 0;
			}
			if (left == null) {
				return 1;
			}
			if (right == null) {
				return -1;
			}
			return right.compareTo(left);
		};
		List<NewsArticleDto> sorted = deduplicated.values().stream()
				.sorted(byPubDateDescNullsLast)
				.limit(poolLimit)
				.toList();

		return new CachedTopicPool(sorted, Instant.now());
	}

	public record CachedTopicPool(List<NewsArticleDto> articles, Instant fetchedAt) {
	}
}
