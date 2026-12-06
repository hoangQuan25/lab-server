package com.lab.demo.calendar;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CalendarNoteRepository extends JpaRepository<CalendarNote, Long> {

	Optional<CalendarNote> findByIdAndUserId(Long id, String userId);

	@Query("""
			SELECT n
			FROM CalendarNote n
			WHERE n.userId = :userId
			  AND n.startDate <= :rangeEnd
			  AND COALESCE(n.endDate, n.startDate) >= :rangeStart
			ORDER BY n.startDate ASC, n.id ASC
			""")
	List<CalendarNote> findOverlappingNotes(
			@Param("userId") String userId,
			@Param("rangeStart") LocalDate rangeStart,
			@Param("rangeEnd") LocalDate rangeEnd
	);

	List<CalendarNote> findByUserIdAndCountdownTrueOrderByStartDateAscIdAsc(String userId);

	long countByUserIdAndCountdownTrueAndStartDateGreaterThanEqual(String userId, LocalDate today);

	@Modifying
	@Query("""
			UPDATE CalendarNote n
			SET n.countdown = false
			WHERE n.userId = :userId
			  AND n.countdown = true
			  AND n.startDate < :today
			""")
	int clearExpiredCountdowns(@Param("userId") String userId, @Param("today") LocalDate today);
}
