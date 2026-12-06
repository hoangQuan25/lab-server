package com.lab.demo.news;

import com.lab.demo.news.dto.NewsFeedResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/news")
@RequiredArgsConstructor
public class NewsController {

	private final NewsService newsService;

	@GetMapping
	public ResponseEntity<NewsFeedResponse> getNews(
			@RequestParam(required = false) String topic,
			@RequestParam(defaultValue = "10") int limit,
			@RequestParam(defaultValue = "true") boolean random
	) {
		return ResponseEntity.ok(newsService.getNews(topic, limit, random));
	}
}
