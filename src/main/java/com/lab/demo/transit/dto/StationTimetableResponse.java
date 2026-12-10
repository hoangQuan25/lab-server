package com.lab.demo.transit.dto;

import java.util.List;

public record StationTimetableResponse(
		boolean configured,
		TransitMetadataResponse.StationHubDto station,
		String calendarType,
		String calendarLabel,
		String tokyoTime,
		List<TimetableGroupDto> groups
) {

	public record UpcomingTrainDto(
			String departureTime,
			String trainType,
			String trainTypeJa,
			String destination,
			String destinationJa,
			String platform
	) {
	}

	public record TimetableGroupDto(
			String lineCode,
			String lineName,
			String lineNameJa,
			String operator,
			String color,
			String directionLabel,
			List<UpcomingTrainDto> upcomingTrains
	) {
	}
}
