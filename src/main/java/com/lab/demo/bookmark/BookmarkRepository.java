package com.lab.demo.bookmark;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookmarkRepository extends JpaRepository<Bookmark, Long> {

	Optional<Bookmark> findByIdAndUserId(Long id, String userId);

	@Query("""
			SELECT b FROM Bookmark b
			WHERE b.userId = :userId
			  AND (:favorite IS NULL OR b.favorite = :favorite)
			ORDER BY b.createdAt DESC, b.id DESC
			""")
	List<Bookmark> findAllByUserIdAndFavorite(
			@Param("userId") String userId,
			@Param("favorite") Boolean favorite
	);

	@Query("""
			SELECT b FROM Bookmark b
			WHERE b.userId = :userId
			  AND (:favorite IS NULL OR b.favorite = :favorite)
			  AND (
			      SELECT COUNT(DISTINCT LOWER(t))
			      FROM Bookmark b2
			      JOIN b2.tags t
			      WHERE b2.id = b.id
			        AND LOWER(t) IN :tags
			  ) = :tagCount
			ORDER BY b.createdAt DESC, b.id DESC
			""")
	List<Bookmark> findAllByUserIdAndAllTagsAndFavorite(
			@Param("userId") String userId,
			@Param("tags") Collection<String> tags,
			@Param("tagCount") long tagCount,
			@Param("favorite") Boolean favorite
	);
}
