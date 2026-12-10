package com.lab.demo.transit;

import java.util.List;

public interface TransitGateway {

	List<OdptTrainInfo> fetchTrainInformation(String operatorId, String apiKey);

	List<OdptRailway> fetchRailways(String operatorId, String apiKey);

	List<OdptStation> fetchStations(String operatorId, String apiKey);

	OdptFare fetchFare(String fromStationId, String toStationId, String apiKey);

	List<OdptStationTimetable> fetchStationTimetables(String stationId, String apiKey);

	record OdptTrainInfo(
			String railwayId,
			String operatorId,
			String statusJa,
			String statusEn,
			String textJa,
			String textEn,
			String updatedAt
	) {
	}

	record OdptRailway(
			String railwayId,
			String operatorId,
			String lineCode,
			String titleEn,
			String titleJa,
			String ascendingDirection,
			String descendingDirection,
			List<OdptStationOrder> stationOrders
	) {
	}

	record OdptStationOrder(
			int index,
			String stationId,
			String titleEn,
			String titleJa
	) {
	}

	record OdptStation(
			String stationId,
			String operatorId,
			String railwayId,
			String stationCode,
			String titleEn,
			String titleJa,
			List<String> connectingRailways,
			List<String> connectingStations
	) {
	}

	record OdptFare(
			String fromStationId,
			String toStationId,
			Integer icCardFare,
			Integer ticketFare
	) {
	}

	record OdptStationTimetable(
			String railwayId,
			String stationId,
			String railDirection,
			String calendar,
			List<OdptTimetableEntry> entries
	) {
	}

	record OdptTimetableEntry(
			String departureTime,
			String trainType,
			List<String> destinationStations,
			String platformNumber
	) {
	}
}
