package com.lab.demo.transit;

import com.lab.demo.transit.TransitMetadataCacheService.StationNode;
import com.lab.demo.transit.TransitMetadataCacheService.TokyoNetworkGraph;
import com.lab.demo.transit.dto.StationTimetableResponse;
import com.lab.demo.transit.dto.StationTimetableResponse.TimetableGroupDto;
import com.lab.demo.transit.dto.StationTimetableResponse.UpcomingTrainDto;
import com.lab.demo.transit.dto.TransitMetadataResponse.StationHubDto;
import com.lab.demo.transit.dto.TransitMetadataResponse.StationLineRefDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TransitTimetableService {

	private static final ZoneId TOKYO_ZONE = ZoneId.of("Asia/Tokyo");
	private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
	private static final int MAX_UPCOMING_PER_DIRECTION = 6;

	private record TrainTypeLabel(String en, String ja) {
	}

	private static final Map<String, TrainTypeLabel> TRAIN_TYPE_MAP = Map.ofEntries(
			Map.entry("Local", new TrainTypeLabel("Local", "各停")),
			Map.entry("Express", new TrainTypeLabel("Express", "急行")),
			Map.entry("Rapid", new TrainTypeLabel("Rapid", "快速")),
			Map.entry("SemiExpress", new TrainTypeLabel("Semi-Express", "準急")),
			Map.entry("CommuterExpress", new TrainTypeLabel("Commuter Express", "通勤急行")),
			Map.entry("CommuterSemiExpress", new TrainTypeLabel("Commuter Semi-Express", "通勤準急")),
			Map.entry("CommuterRapid", new TrainTypeLabel("Commuter Rapid", "通勤快速")),
			Map.entry("LimitedExpress", new TrainTypeLabel("Limited Express", "特急")),
			Map.entry("RapidExpress", new TrainTypeLabel("Rapid Express", "快急")),
			Map.entry("F-Liner", new TrainTypeLabel("F-Liner", "Fライナー")),
			Map.entry("AirportRapid", new TrainTypeLabel("Airport Rapid", "エアポート快特")),
			Map.entry("AirportLimitedExpress", new TrainTypeLabel("Airport Ltd. Exp.", "エアポート快特"))
	);

	private final TransitMetadataCacheService metadataCacheService;
	private final TransitTimetableCacheService timetableCacheService;

	public StationTimetableResponse getStationTimetable(String hubId) {
		if (hubId == null || hubId.isBlank()) {
			throw new IllegalArgumentException("Mã nhà ga không hợp lệ.");
		}

		TokyoNetworkGraph graph = metadataCacheService.getTokyoNetworkGraph();
		if (!graph.configured()) {
			return new StationTimetableResponse(false, null, "Weekday", "Ngày thường", "", List.of());
		}

		StationHubDto hub = graph.hubsById().get(hubId);
		if (hub == null) {
			throw new IllegalArgumentException("Không tìm thấy ga đã chọn trong mạng lưới Tokyo Metro / Toei.");
		}

		ZonedDateTime nowTokyo = ZonedDateTime.now(TOKYO_ZONE);
		DayOfWeek dow = nowTokyo.getDayOfWeek();
		boolean isWeekend = dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY;
		String calendarType = isWeekend ? "SaturdayHoliday" : "Weekday";
		String calendarLabel = isWeekend ? "Cuối tuần / Lễ (SaturdayHoliday)" : "Ngày thường (Weekday)";
		String currentTimeStr = nowTokyo.toLocalTime().format(TIME_FORMATTER);

		List<TimetableGroupDto> groups = new ArrayList<>();
		for (StationLineRefDto lineRef : hub.lines()) {
			List<TransitGateway.OdptStationTimetable> allTimetables =
					timetableCacheService.getStationTimetables(lineRef.stationId());
			if (allTimetables.isEmpty()) {
				continue;
			}

			List<TransitGateway.OdptStationTimetable> matching = allTimetables.stream()
					.filter(tt -> tt.calendar() != null && tt.calendar().endsWith(calendarType))
					.toList();
			if (matching.isEmpty()) {
				matching = allTimetables;
			}

			// Deduplicate by railDirection
			for (TransitGateway.OdptStationTimetable tt : matching) {
				List<UpcomingTrainDto> upcoming = extractUpcoming(tt.entries(), currentTimeStr, graph);
				String directionLabel = formatDirection(tt.railDirection(), upcoming);
				groups.add(new TimetableGroupDto(
						lineRef.code(),
						lineRef.name(),
						lineRef.nameJa(),
						lineRef.operator(),
						lineRef.color(),
						directionLabel,
						upcoming
				));
			}
		}

		return new StationTimetableResponse(
				true,
				hub,
				calendarType,
				calendarLabel,
				currentTimeStr,
				groups
		);
	}

	private List<UpcomingTrainDto> extractUpcoming(
			List<TransitGateway.OdptTimetableEntry> entries,
			String currentTimeStr,
			TokyoNetworkGraph graph
	) {
		if (entries == null || entries.isEmpty()) {
			return List.of();
		}

		List<TransitGateway.OdptTimetableEntry> upcomingEntries = entries.stream()
				.filter(e -> e.departureTime() != null && e.departureTime().compareTo(currentTimeStr) >= 0)
				.limit(MAX_UPCOMING_PER_DIRECTION)
				.toList();

		if (upcomingEntries.isEmpty()) {
			// Late night after last train: show first few trains of the day
			upcomingEntries = entries.stream()
					.filter(e -> e.departureTime() != null)
					.limit(MAX_UPCOMING_PER_DIRECTION)
					.toList();
		}

		return upcomingEntries.stream()
				.map(entry -> toUpcomingDto(entry, graph))
				.toList();
	}

	private UpcomingTrainDto toUpcomingDto(TransitGateway.OdptTimetableEntry entry, TokyoNetworkGraph graph) {
		TrainTypeLabel type = resolveTrainType(entry.trainType());
		String destId = (entry.destinationStations() != null && !entry.destinationStations().isEmpty())
				? entry.destinationStations().getFirst()
				: null;

		String destEn = "";
		String destJa = "";
		if (destId != null) {
			StationNode destNode = graph.nodesByStationId().get(destId);
			if (destNode != null) {
				destEn = destNode.nameEn();
				destJa = destNode.nameJa();
			} else {
				destEn = extractTail(destId);
				destJa = destEn;
			}
		}

		String platform = (entry.platformNumber() != null && !entry.platformNumber().isBlank())
				? entry.platformNumber().trim()
				: null;

		return new UpcomingTrainDto(
				entry.departureTime(),
				type.en(),
				type.ja(),
				destEn,
				destJa,
				platform
		);
	}

	private TrainTypeLabel resolveTrainType(String rawType) {
		String key = extractTail(rawType);
		if (key.isEmpty()) {
			return new TrainTypeLabel("Local", "各停");
		}
		TrainTypeLabel mapped = TRAIN_TYPE_MAP.get(key);
		if (mapped != null) {
			return mapped;
		}
		return new TrainTypeLabel(key, key);
	}

	private String formatDirection(String railDirection, List<UpcomingTrainDto> upcoming) {
		String tail = extractTail(railDirection);
		int colonIdx = tail.indexOf(':');
		if (colonIdx >= 0) {
			tail = tail.substring(colonIdx + 1);
		}
		if ("InnerLoop".equalsIgnoreCase(tail)) {
			return "Vòng trong (内回り)";
		}
		if ("OuterLoop".equalsIgnoreCase(tail)) {
			return "Vòng ngoài (外回り)";
		}
		if ("Inbound".equalsIgnoreCase(tail)) {
			return "Chiều vào (Inbound)";
		}
		if ("Outbound".equalsIgnoreCase(tail)) {
			return "Chiều ra (Outbound)";
		}
		if (!tail.isEmpty()) {
			return "Hướng " + tail;
		}
		if (!upcoming.isEmpty() && !upcoming.getFirst().destination().isEmpty()) {
			return "Hướng " + upcoming.getFirst().destination();
		}
		return "Chiều đi";
	}

	private String extractTail(String id) {
		if (id == null || id.isBlank()) {
			return "";
		}
		int idx = id.lastIndexOf('.');
		return idx >= 0 ? id.substring(idx + 1) : id;
	}
}
