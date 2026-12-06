package com.lab.demo.transit.dto;

import com.lab.demo.transit.TransitStatus;

public record TransitLineStatusDto(
		String code,
		String name,
		String nameJa,
		String operator,
		String color,
		TransitStatus status,
		String statusLabel,
		String detailJa,
		String detailEn,
		String updatedAt
) {
}
