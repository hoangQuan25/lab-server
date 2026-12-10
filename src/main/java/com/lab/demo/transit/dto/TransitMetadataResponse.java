package com.lab.demo.transit.dto;

import java.util.List;

public record TransitMetadataResponse(
		boolean configured,
		List<TransitLineDetailDto> lines,
		List<StationHubDto> stations
) {

	public record LineBadgeDto(
			String code,
			String name,
			String nameJa,
			String operator,
			String color
	) {
	}

	public record LineStationDto(
			String stationId,
			String hubId,
			String code,
			String name,
			String nameJa,
			List<LineBadgeDto> connectingLines
	) {
	}

	public record TransitLineDetailDto(
			String code,
			String name,
			String nameJa,
			String operator,
			String color,
			List<LineStationDto> stations
	) {
	}

	public record StationLineRefDto(
			String code,
			String name,
			String nameJa,
			String operator,
			String color,
			String stationId,
			String stationCode
	) {
	}

	public record StationHubDto(
			String hubId,
			String name,
			String nameJa,
			List<String> codes,
			List<StationLineRefDto> lines
	) {
	}
}
