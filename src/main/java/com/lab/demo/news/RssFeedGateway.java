package com.lab.demo.news;

import com.lab.demo.news.dto.NewsArticleDto;

import java.util.List;

/**
 * Abstraction for fetching and parsing articles from a single RSS/Atom feed source.
 */
public interface RssFeedGateway {

	List<NewsArticleDto> fetchFeed(NewsProperties.FeedSource source);
}
