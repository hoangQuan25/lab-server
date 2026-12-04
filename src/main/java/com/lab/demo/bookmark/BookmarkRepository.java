package com.lab.demo.bookmark;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BookmarkRepository extends JpaRepository<Bookmark, Long> {

	Optional<Bookmark> findByIdAndUserId(Long id, String userId);

	@Query("""
			SELECT b FROM Bookmark b
			WHERE b.userId = :userId
			  AND (:tag IS NULL OR b.tag = :tag)
			  AND (:favorite IS NULL OR b.favorite = :favorite)
			ORDER BY b.createdAt DESC, b.id DESC
			""")
	List<Bookmark> findAllByUserIdAndFilters(
			@Param("userId") String userId,
			@Param("tag") String tag,
			@Param("favorite") Boolean favorite
	);
}
