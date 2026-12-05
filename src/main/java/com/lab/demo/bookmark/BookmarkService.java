package com.lab.demo.bookmark;

import com.lab.demo.bookmark.dto.BookmarkResponse;
import com.lab.demo.bookmark.dto.CreateBookmarkRequest;
import com.lab.demo.bookmark.dto.UpdateBookmarkRequest;
import com.lab.demo.exception.BookmarkNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class BookmarkService {

	private final BookmarkRepository bookmarkRepository;

	@Transactional(readOnly = true)
	public List<BookmarkResponse> listBookmarks(String userId, List<String> tags, Boolean favorite) {
		List<String> filterTags = normalizeFilterTags(tags);
		List<Bookmark> bookmarks = filterTags.isEmpty()
				? bookmarkRepository.findAllByUserIdAndFavorite(userId, favorite)
				: bookmarkRepository.findAllByUserIdAndAllTagsAndFavorite(
						userId, filterTags, filterTags.size(), favorite);
		return bookmarks.stream()
				.map(BookmarkResponse::from)
				.toList();
	}

	@Transactional
	public BookmarkResponse createBookmark(String userId, CreateBookmarkRequest request) {
		Bookmark bookmark = new Bookmark();
		bookmark.setUserId(userId);
		bookmark.setTitle(request.title().trim());
		bookmark.setUrl(request.url().trim());
		bookmark.getTags().addAll(normalizeTags(request.tags()));
		bookmark.setFavorite(Boolean.TRUE.equals(request.isFavorite()));

		Bookmark saved = bookmarkRepository.save(bookmark);
		return BookmarkResponse.from(saved);
	}

	@Transactional
	public BookmarkResponse updateBookmark(String userId, Long id, UpdateBookmarkRequest request) {
		Bookmark bookmark = findOwnedBookmark(userId, id);

		if (request.title() != null) {
			String trimmedTitle = request.title().trim();
			if (trimmedTitle.isEmpty()) {
				throw new IllegalArgumentException("Title must not be blank");
			}
			bookmark.setTitle(trimmedTitle);
		}

		if (request.url() != null) {
			bookmark.setUrl(request.url().trim());
		}

		if (request.tags() != null) {
			bookmark.getTags().clear();
			bookmark.getTags().addAll(normalizeTags(request.tags()));
		}

		if (request.isFavorite() != null) {
			bookmark.setFavorite(request.isFavorite());
		}

		Bookmark saved = bookmarkRepository.save(bookmark);
		return BookmarkResponse.from(saved);
	}

	@Transactional
	public void deleteBookmark(String userId, Long id) {
		Bookmark bookmark = findOwnedBookmark(userId, id);
		bookmarkRepository.delete(bookmark);
	}

	@NonNull
	private Bookmark findOwnedBookmark(String userId, Long id) {
		Bookmark bookmark = bookmarkRepository.findByIdAndUserId(id, userId).orElse(null);
		if (bookmark == null) {
			throw new BookmarkNotFoundException();
		}
		return bookmark;
	}

	private Set<String> normalizeTags(List<String> rawTags) {
		if (rawTags == null || rawTags.isEmpty()) {
			return new LinkedHashSet<>();
		}
		Set<String> normalized = new LinkedHashSet<>();
		Set<String> seenLower = new HashSet<>();
		for (String raw : rawTags) {
			if (raw == null) {
				continue;
			}
			String trimmed = raw.trim();
			if (trimmed.isEmpty()) {
				continue;
			}
			if (seenLower.add(trimmed.toLowerCase(Locale.ROOT))) {
				normalized.add(trimmed);
			}
		}
		return normalized;
	}

	private List<String> normalizeFilterTags(List<String> rawTags) {
		if (rawTags == null || rawTags.isEmpty()) {
			return List.of();
		}
		Set<String> normalized = new LinkedHashSet<>();
		for (String raw : rawTags) {
			if (raw == null) {
				continue;
			}
			String trimmed = raw.trim();
			if (!trimmed.isEmpty()) {
				normalized.add(trimmed.toLowerCase(Locale.ROOT));
			}
		}
		return List.copyOf(normalized);
	}
}
