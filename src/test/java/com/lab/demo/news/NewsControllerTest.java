package com.lab.demo.news;

import com.lab.demo.config.CacheConfig;
import com.lab.demo.news.dto.NewsArticleDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@SuppressWarnings("null")
class NewsControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private CacheManager cacheManager;

	@MockitoBean
	private RssFeedGateway rssFeedGateway;

	@BeforeEach
	void clearCache() {
		Cache cache = cacheManager.getCache(CacheConfig.NEWS_FEEDS_CACHE);
		if (cache != null) {
			cache.clear();
		}
	}

	@Test
	void newsRejectsUnauthenticatedRequest() throws Exception {
		mockMvc.perform(get("/api/v1/news"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void returnsTopicArticlesDeduplicatedSortedAndCached() throws Exception {
		when(rssFeedGateway.fetchFeed(any())).thenAnswer(inv -> {
			NewsProperties.FeedSource src = inv.getArgument(0);
			if ("VnExpress".equals(src.getName())) {
				return List.of(
						new NewsArticleDto("Tin mới nhất", "https://vnexpress.net/a1", "VnExpress", Instant.parse("2026-12-06T09:00:00Z")),
						new NewsArticleDto("Tin trùng link", "https://example.com/shared", "VnExpress", Instant.parse("2026-12-06T08:00:00Z"))
				);
			}
			return List.of(
					new NewsArticleDto("Tin trùng link bản 2", "https://example.com/shared", "24h.com.vn", Instant.parse("2026-12-06T08:00:00Z")),
					new NewsArticleDto("Tin cũ hơn", "https://24h.com.vn/a2", "24h.com.vn", Instant.parse("2026-12-06T07:00:00Z"))
			);
		});

		// First call populates cache
		mockMvc.perform(get("/api/v1/news")
						.param("topic", "vn")
						.param("limit", "2")
						.param("random", "false")
						.with(jwt().jwt(b -> b.subject("user-1"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.topic", is("vn")))
				.andExpect(jsonPath("$.topics", hasSize(6)))
				.andExpect(jsonPath("$.articles", hasSize(2)))
				.andExpect(jsonPath("$.articles[0].title", is("Tin mới nhất")));

		// Second call with random=true hits cache without calling gateway again
		mockMvc.perform(get("/api/v1/news")
						.param("topic", "vn")
						.param("limit", "3")
						.param("random", "true")
						.with(jwt().jwt(b -> b.subject("user-1"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.articles", hasSize(3)));

		// vn has 2 feeds, so gateway called once per feed on first call only
		verify(rssFeedGateway, times(2)).fetchFeed(any());
	}

	@Test
	void rejectsUnknownTopicOrInvalidLimit() throws Exception {
		mockMvc.perform(get("/api/v1/news")
						.param("topic", "unknown")
						.with(jwt().jwt(b -> b.subject("user-1"))))
				.andExpect(status().isBadRequest());

		mockMvc.perform(get("/api/v1/news")
						.param("topic", "ai")
						.param("limit", "50")
						.with(jwt().jwt(b -> b.subject("user-1"))))
				.andExpect(status().isBadRequest());
	}

	@Test
	void romeParserHandlesRssAndAtomAndRejectsUnsafeLinks() throws Exception {
		RomeRssFeedGateway parser = new RomeRssFeedGateway(new NewsProperties());

		String rssXml = """
				<?xml version="1.0" encoding="UTF-8"?>
				<rss version="2.0">
				  <channel>
				    <title>Test RSS</title>
				    <item>
				      <title>&lt;b&gt;Hello&lt;/b&gt; &amp; World</title>
				      <link>https://example.com/news-1</link>
				      <pubDate>Sun, 06 Dec 2026 09:00:00 GMT</pubDate>
				    </item>
				    <item>
				      <title>XSS Attempt</title>
				      <link>javascript:alert(1)</link>
				    </item>
				  </channel>
				</rss>
				""";

		List<NewsArticleDto> rssArticles = parser.parseFeedBytes("TestSource", rssXml.getBytes(StandardCharsets.UTF_8));
		assertThat(rssArticles).hasSize(1);
		assertThat(rssArticles.get(0).title()).isEqualTo("Hello & World");
		assertThat(rssArticles.get(0).link()).isEqualTo("https://example.com/news-1");
		assertThat(rssArticles.get(0).source()).isEqualTo("TestSource");

		String atomXml = """
				<?xml version="1.0" encoding="UTF-8"?>
				<feed xmlns="http://www.w3.org/2005/Atom">
				  <title>The Verge AI</title>
				  <entry>
				    <title>Atom Entry</title>
				    <link href="https://www.theverge.com/ai/1" rel="alternate"/>
				    <updated>2026-12-06T08:30:00Z</updated>
				  </entry>
				</feed>
				""";

		List<NewsArticleDto> atomArticles = parser.parseFeedBytes("The Verge AI", atomXml.getBytes(StandardCharsets.UTF_8));
		assertThat(atomArticles).hasSize(1);
		assertThat(atomArticles.get(0).title()).isEqualTo("Atom Entry");
		assertThat(atomArticles.get(0).pubDate()).isEqualTo(Instant.parse("2026-12-06T08:30:00Z"));
	}
}
