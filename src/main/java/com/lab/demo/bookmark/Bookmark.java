package com.lab.demo.bookmark;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(
		name = "bookmarks",
		indexes = {
				@Index(name = "idx_bookmarks_user_id", columnList = "user_id")
		}
)
@Getter
@Setter
@NoArgsConstructor
public class Bookmark {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false, length = 128)
	private String userId;

	@Column(name = "title", nullable = false, length = 255)
	private String title;

	@Column(name = "url", nullable = false, length = 2048)
	private String url;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(
			name = "bookmark_tags",
			joinColumns = @JoinColumn(name = "bookmark_id"),
			indexes = @Index(name = "idx_bookmark_tags_tag", columnList = "tag")
	)
	@Column(name = "tag", nullable = false, length = 50)
	private Set<String> tags = new LinkedHashSet<>();

	@Column(name = "is_favorite", nullable = false)
	private boolean favorite = false;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		this.createdAt = now;
		this.updatedAt = now;
	}

	@PreUpdate
	void onUpdate() {
		this.updatedAt = Instant.now();
	}
}
