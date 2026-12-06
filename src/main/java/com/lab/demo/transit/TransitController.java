package com.lab.demo.transit;

import com.lab.demo.transit.dto.TransitOverviewResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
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
}
