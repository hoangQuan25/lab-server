package com.lab.demo.transit;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.lab.demo.exception.ExternalServiceException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Component
public class HttpTransitGateway implements TransitGateway {

	private static final ParameterizedTypeReference<List<OdptTrainInfoRaw>> TRAIN_INFO_TYPE =
			new ParameterizedTypeReference<>() {
			};
	private static final ParameterizedTypeReference<List<OdptRailwayRaw>> RAILWAY_TYPE =
			new ParameterizedTypeReference<>() {
			};
	private static final ParameterizedTypeReference<List<OdptStationRaw>> STATION_TYPE =
			new ParameterizedTypeReference<>() {
			};
	private static final ParameterizedTypeReference<List<OdptFareRaw>> FARE_TYPE =
			new ParameterizedTypeReference<>() {
			};
	private static final ParameterizedTypeReference<List<OdptStationTimetableRaw>> TIMETABLE_TYPE =
			new ParameterizedTypeReference<>() {
			};

	private final RestClient restClient;

	public HttpTransitGateway(TransitProperties properties) {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(properties.getConnectTimeoutMs());
		requestFactory.setReadTimeout(properties.getReadTimeoutMs());

		this.restClient = RestClient.builder()
				.baseUrl(Objects.requireNonNull(properties.getBaseUrl()))
				.requestFactory(requestFactory)
				.build();
	}

	@Override
	public List<OdptTrainInfo> fetchTrainInformation(String operatorId, String apiKey) {
		try {
			List<OdptTrainInfoRaw> rawList = restClient.get()
					.uri(uriBuilder -> uriBuilder
							.path("/api/v4/odpt:TrainInformation")
							.queryParam("odpt:operator", operatorId)
							.queryParam("acl:consumerKey", apiKey)
							.build())
					.retrieve()
					.body(Objects.requireNonNull(TRAIN_INFO_TYPE));

			if (rawList == null) {
				return Collections.emptyList();
			}

			return rawList.stream()
					.map(item -> new OdptTrainInfo(
							item.railway(),
							item.operator(),
							extractLang(item.trainInformationStatus(), "ja"),
							extractLang(item.trainInformationStatus(), "en"),
							extractLang(item.trainInformationText(), "ja"),
							extractLang(item.trainInformationText(), "en"),
							item.date()
					))
					.toList();
		} catch (Exception ex) {
			log.warn("Failed to fetch ODPT train information for operator={}: {}", operatorId, ex.getMessage());
			throw new ExternalServiceException("Không thể kết nối dữ liệu tàu điện ODPT.", ex);
		}
	}

	@Override
	public List<OdptRailway> fetchRailways(String operatorId, String apiKey) {
		try {
			List<OdptRailwayRaw> rawList = restClient.get()
					.uri(uriBuilder -> uriBuilder
							.path("/api/v4/odpt:Railway")
							.queryParam("odpt:operator", operatorId)
							.queryParam("acl:consumerKey", apiKey)
							.build())
					.retrieve()
					.body(Objects.requireNonNull(RAILWAY_TYPE));

			if (rawList == null) {
				return Collections.emptyList();
			}

			return rawList.stream()
					.map(item -> new OdptRailway(
							item.sameAs(),
							item.operator(),
							item.lineCode(),
							firstNonBlank(extractLang(item.railwayTitle(), "en"), item.title()),
							extractLang(item.railwayTitle(), "ja"),
							item.ascendingRailDirection(),
							item.descendingRailDirection(),
							item.stationOrder() == null
									? List.of()
									: item.stationOrder().stream()
									.map(order -> new OdptStationOrder(
											order.index() == null ? 0 : order.index(),
											order.station(),
											extractLang(order.stationTitle(), "en"),
											extractLang(order.stationTitle(), "ja")
									))
									.toList()
					))
					.toList();
		} catch (Exception ex) {
			log.warn("Failed to fetch ODPT railways for operator={}: {}", operatorId, ex.getMessage());
			throw new ExternalServiceException("Không thể tải danh sách tuyến tàu từ ODPT.", ex);
		}
	}

	@Override
	public List<OdptStation> fetchStations(String operatorId, String apiKey) {
		try {
			List<OdptStationRaw> rawList = restClient.get()
					.uri(uriBuilder -> uriBuilder
							.path("/api/v4/odpt:Station")
							.queryParam("odpt:operator", operatorId)
							.queryParam("acl:consumerKey", apiKey)
							.build())
					.retrieve()
					.body(Objects.requireNonNull(STATION_TYPE));

			if (rawList == null) {
				return Collections.emptyList();
			}

			return rawList.stream()
					.map(item -> new OdptStation(
							item.sameAs(),
							item.operator(),
							item.railway(),
							item.stationCode(),
							firstNonBlank(extractLang(item.stationTitle(), "en"), item.title()),
							extractLang(item.stationTitle(), "ja"),
							item.connectingRailway() == null ? List.of() : item.connectingRailway(),
							item.connectingStation() == null ? List.of() : item.connectingStation()
					))
					.toList();
		} catch (Exception ex) {
			log.warn("Failed to fetch ODPT stations for operator={}: {}", operatorId, ex.getMessage());
			throw new ExternalServiceException("Không thể tải danh sách nhà ga từ ODPT.", ex);
		}
	}

	@Override
	public OdptFare fetchFare(String fromStationId, String toStationId, String apiKey) {
		try {
			List<OdptFareRaw> rawList = restClient.get()
					.uri(uriBuilder -> uriBuilder
							.path("/api/v4/odpt:RailwayFare")
							.queryParam("odpt:fromStation", fromStationId)
							.queryParam("odpt:toStation", toStationId)
							.queryParam("acl:consumerKey", apiKey)
							.build())
					.retrieve()
					.body(Objects.requireNonNull(FARE_TYPE));

			if (rawList == null || rawList.isEmpty()) {
				return null;
			}

			OdptFareRaw first = rawList.getFirst();
			return new OdptFare(
					first.fromStation(),
					first.toStation(),
					first.icCardFare(),
					first.ticketFare()
			);
		} catch (Exception ex) {
			log.debug("Failed to fetch ODPT fare from {} to {}: {}", fromStationId, toStationId, ex.getMessage());
			return null;
		}
	}

	@Override
	public List<OdptStationTimetable> fetchStationTimetables(String stationId, String apiKey) {
		try {
			List<OdptStationTimetableRaw> rawList = restClient.get()
					.uri(uriBuilder -> uriBuilder
							.path("/api/v4/odpt:StationTimetable")
							.queryParam("odpt:station", stationId)
							.queryParam("acl:consumerKey", apiKey)
							.build())
					.retrieve()
					.body(Objects.requireNonNull(TIMETABLE_TYPE));

			if (rawList == null) {
				return Collections.emptyList();
			}

			return rawList.stream()
					.map(item -> new OdptStationTimetable(
							item.railway(),
							item.station(),
							item.railDirection(),
							item.calendar(),
							item.stationTimetableObject() == null
									? List.of()
									: item.stationTimetableObject().stream()
									.map(entry -> new OdptTimetableEntry(
											entry.departureTime(),
											entry.trainType(),
											entry.destinationStation() == null ? List.of() : entry.destinationStation(),
											entry.platformNumber()
									))
									.toList()
					))
					.toList();
		} catch (Exception ex) {
			log.warn("Failed to fetch ODPT station timetable for station={}: {}", stationId, ex.getMessage());
			throw new ExternalServiceException("Không thể tải giờ tàu của nhà ga từ ODPT.", ex);
		}
	}

	private String extractLang(Map<String, String> map, String lang) {
		if (map == null) {
			return null;
		}
		return map.get(lang);
	}

	private String firstNonBlank(String primary, String fallback) {
		if (primary != null && !primary.isBlank()) {
			return primary;
		}
		return fallback;
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OdptTrainInfoRaw(
			@JsonProperty("odpt:railway") String railway,
			@JsonProperty("odpt:operator") String operator,
			@JsonProperty("odpt:trainInformationStatus") Map<String, String> trainInformationStatus,
			@JsonProperty("odpt:trainInformationText") Map<String, String> trainInformationText,
			@JsonProperty("dc:date") String date
	) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OdptRailwayRaw(
			@JsonProperty("owl:sameAs") String sameAs,
			@JsonProperty("odpt:operator") String operator,
			@JsonProperty("odpt:lineCode") String lineCode,
			@JsonProperty("dc:title") String title,
			@JsonProperty("odpt:railwayTitle") Map<String, String> railwayTitle,
			@JsonProperty("odpt:ascendingRailDirection") String ascendingRailDirection,
			@JsonProperty("odpt:descendingRailDirection") String descendingRailDirection,
			@JsonProperty("odpt:stationOrder") List<OdptStationOrderRaw> stationOrder
	) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OdptStationOrderRaw(
			@JsonProperty("odpt:index") Integer index,
			@JsonProperty("odpt:station") String station,
			@JsonProperty("odpt:stationTitle") Map<String, String> stationTitle
	) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OdptStationRaw(
			@JsonProperty("owl:sameAs") String sameAs,
			@JsonProperty("odpt:operator") String operator,
			@JsonProperty("odpt:railway") String railway,
			@JsonProperty("odpt:stationCode") String stationCode,
			@JsonProperty("dc:title") String title,
			@JsonProperty("odpt:stationTitle") Map<String, String> stationTitle,
			@JsonProperty("odpt:connectingRailway") List<String> connectingRailway,
			@JsonProperty("odpt:connectingStation") List<String> connectingStation
	) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OdptFareRaw(
			@JsonProperty("odpt:fromStation") String fromStation,
			@JsonProperty("odpt:toStation") String toStation,
			@JsonProperty("odpt:icCardFare") Integer icCardFare,
			@JsonProperty("odpt:ticketFare") Integer ticketFare
	) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OdptStationTimetableRaw(
			@JsonProperty("odpt:railway") String railway,
			@JsonProperty("odpt:station") String station,
			@JsonProperty("odpt:railDirection") String railDirection,
			@JsonProperty("odpt:calendar") String calendar,
			@JsonProperty("odpt:stationTimetableObject") List<OdptTimetableEntryRaw> stationTimetableObject
	) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OdptTimetableEntryRaw(
			@JsonProperty("odpt:departureTime") String departureTime,
			@JsonProperty("odpt:trainType") String trainType,
			@JsonProperty("odpt:destinationStation") List<String> destinationStation,
			@JsonProperty("odpt:platformNumber") String platformNumber
	) {
	}
}
