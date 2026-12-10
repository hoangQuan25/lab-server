package com.lab.demo.transit;

import com.lab.demo.transit.dto.StationTimetableResponse;
import com.lab.demo.transit.dto.TransitMetadataResponse;
import com.lab.demo.transit.dto.TransitOverviewResponse;
import com.lab.demo.transit.dto.TransitRouteResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transit")
@RequiredArgsConstructor
public class TransitController {

	private final TransitService transitService;

	@GetMapping("/tokyo")
	public ResponseEntity<TransitOverviewResponse> getTokyoTransit(
			@RequestParam(defaultValue = "false") boolean refresh
	) {
		return ResponseEntity.ok(transitService.getTokyoTransit(refresh));
	}

	@GetMapping("/tokyo/metadata")
	public ResponseEntity<TransitMetadataResponse> getTokyoMetadata() {
		return ResponseEntity.ok(transitService.getTokyoMetadata());
	}

	@GetMapping("/tokyo/route")
	public ResponseEntity<TransitRouteResponse> findTokyoRoutes(
			@RequestParam String from,
			@RequestParam String to
	) {
		return ResponseEntity.ok(transitService.findTokyoRoutes(from, to));
	}

	@GetMapping("/tokyo/stations/{hubId}/timetable")
	public ResponseEntity<StationTimetableResponse> getStationTimetable(
			@PathVariable String hubId
	) {
		return ResponseEntity.ok(transitService.getStationTimetable(hubId));
	}
}
