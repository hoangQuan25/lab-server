package com.lab.demo.transit.dto;

import com.lab.demo.transit.TransitStatus;

import java.util.List;

public record TransitRouteResponse(
		boolean configured,
		StationNodeDto from,
		StationNodeDto to,
		List<RouteOptionDto> routes
) {

	public record StationNodeDto(
			String hubId,
			String name,
			String nameJa,
			String code
	) {
	}

	public record RouteSegmentDto(
			String lineCode,
			String lineName,
			String lineNameJa,
			String operator,
			String color,
			TransitStatus lineStatus,
			String lineStatusLabel,
			String directionLabel,
			StationNodeDto fromStation,
			StationNodeDto toStation,
			int stopCount,
			int durationMinutes,
			List<StationNodeDto> intermediateStations
	) {
	}

	public record RouteOptionDto(
			String label,
			int totalMinutes,
			int transferCount,
			Integer fareIc,
			Integer fareTicket,
			boolean transferDiscountApplied,
			String fareNote,
			boolean hasDelayedLine,
			List<RouteSegmentDto> segments
	) {
	}
}
