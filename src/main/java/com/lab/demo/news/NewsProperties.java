package com.lab.demo.news;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.news")
public class NewsProperties {

	private long cacheTtlMinutes = 20;
	private int poolSizePerTopic = 50;
	private int connectTimeoutMs = 3000;
	private int readTimeoutMs = 5000;
	private String userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
	private Map<String, TopicConfig> topics = new LinkedHashMap<>();

	@Getter
	@Setter
	public static class TopicConfig {
		private String label;
		private List<FeedSource> feeds = new ArrayList<>();
	}

	@Getter
	@Setter
	public static class FeedSource {
		private String name;
		private String url;
	}
}
