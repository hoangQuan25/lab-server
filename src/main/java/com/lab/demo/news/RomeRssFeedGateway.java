package com.lab.demo.news;

import com.lab.demo.news.dto.NewsArticleDto;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.SyndFeedInput;
import com.rometools.rome.io.XmlReader;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Slf4j
@Component
public class RomeRssFeedGateway implements RssFeedGateway {

	private static final String ACCEPT_HEADER =
			"application/rss+xml, application/atom+xml, application/xml, text/xml;q=0.9, */*;q=0.8";

	private final NewsProperties properties;
	private final HttpClient httpClient;

	public RomeRssFeedGateway(NewsProperties properties) {
		this.properties = properties;
		this.httpClient = HttpClient.newBuilder()
				.followRedirects(HttpClient.Redirect.NORMAL)
				.connectTimeout(Duration.ofMillis(Math.max(500, properties.getConnectTimeoutMs())))
				.build();
	}

	@Override
	public List<NewsArticleDto> fetchFeed(NewsProperties.FeedSource source) {
		if (source == null || source.getUrl() == null || !isSafeHttpUrl(source.getUrl())) {
			return List.of();
		}

		String feedUrl = source.getUrl().trim();
		String userAgent = properties.getUserAgent() != null
				? properties.getUserAgent()
				: "Mozilla/5.0";
		try {
			HttpRequest request = HttpRequest.newBuilder()
					.uri(URI.create(feedUrl))
					.timeout(Duration.ofMillis(Math.max(1000, properties.getReadTimeoutMs())))
					.header("User-Agent", userAgent)
					.header("Accept", ACCEPT_HEADER)
					.header("Accept-Language", "vi,en-US;q=0.9,en;q=0.8")
					.GET()
					.build();

			HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
			if (response.statusCode() < 200 || response.statusCode() >= 300) {
				log.warn("RSS source '{}' returned HTTP {}", source.getName(), response.statusCode());
				return List.of();
			}

			byte[] body = response.body();
			if (body == null || body.length == 0) {
				return List.of();
			}

			return parseFeedBytes(source.getName(), body);
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			log.warn("Interrupted while fetching RSS source '{}'", source.getName());
			return List.of();
		} catch (Exception ex) {
			log.warn("Failed to fetch RSS source '{}' ({}): {}", source.getName(), source.getUrl(), ex.getMessage());
			return List.of();
		}
	}

	List<NewsArticleDto> parseFeedBytes(String sourceName, byte[] xmlBytes) throws Exception {
		SyndFeedInput input = new SyndFeedInput();
		try (XmlReader reader = new XmlReader(new ByteArrayInputStream(xmlBytes))) {
			SyndFeed feed = input.build(reader);
			String resolvedSource = (sourceName != null && !sourceName.isBlank())
					? sourceName.trim()
					: sanitizeText(feed.getTitle());

			List<NewsArticleDto> articles = new ArrayList<>();
			if (feed.getEntries() == null) {
				return articles;
			}

			for (SyndEntry entry : feed.getEntries()) {
				String title = sanitizeText(entry.getTitle());
				String rawLink = entry.getLink();
				String link = rawLink != null ? rawLink.trim() : null;
				if (title.isBlank() || link == null || !isSafeHttpUrl(link)) {
					continue;
				}
				Date rawDate = entry.getPublishedDate() != null ? entry.getPublishedDate() : entry.getUpdatedDate();
				Instant pubDate = rawDate != null ? rawDate.toInstant() : null;
				articles.add(new NewsArticleDto(title, link, resolvedSource, pubDate));
			}
			return articles;
		}
	}

	private String sanitizeText(String raw) {
		if (raw == null || raw.isBlank()) {
			return "";
		}
		String noHtml = Objects.requireNonNull(raw.replaceAll("<[^>]*>", " "));
		return HtmlUtils.htmlUnescape(noHtml).replaceAll("\\s+", " ").trim();
	}

	private boolean isSafeHttpUrl(String candidate) {
		if (candidate == null || candidate.isBlank()) {
			return false;
		}
		try {
			URI uri = URI.create(candidate.trim());
			String scheme = uri.getScheme();
			String host = uri.getHost();
			return scheme != null
					&& ("http".equals(scheme.toLowerCase(Locale.ROOT))
					|| "https".equals(scheme.toLowerCase(Locale.ROOT)))
					&& host != null
					&& !host.isBlank();
		} catch (IllegalArgumentException ex) {
			return false;
		}
	}
}
