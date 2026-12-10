package com.lab.demo.transit;

import com.lab.demo.transit.dto.StationTimetableResponse;
import com.lab.demo.transit.dto.TransitMetadataResponse;
import com.lab.demo.transit.dto.TransitOverviewResponse;
import com.lab.demo.transit.dto.TransitRouteResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TransitService {

	private final TransitCacheService transitCacheService;
	private final TransitMetadataCacheService transitMetadataCacheService;
	private final TransitRoutingService transitRoutingService;
	private final TransitTimetableService transitTimetableService;

	public TransitOverviewResponse getTokyoTransit(boolean refresh) {
		if (refresh) {
			transitCacheService.evictTokyoTransit();
		}
		return transitCacheService.getCachedTokyoTransit();
	}

	public TransitMetadataResponse getTokyoMetadata() {
		return transitMetadataCacheService.getTokyoNetworkGraph().metadata();
	}

	public TransitRouteResponse findTokyoRoutes(String fromHubId, String toHubId) {
		return transitRoutingService.findRoutes(fromHubId, toHubId);
	}

	public StationTimetableResponse getStationTimetable(String hubId) {
		return transitTimetableService.getStationTimetable(hubId);
	}
}
