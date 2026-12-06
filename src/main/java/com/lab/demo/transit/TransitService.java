package com.lab.demo.transit;

import com.lab.demo.transit.dto.TransitOverviewResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TransitService {

	private final TransitCacheService transitCacheService;

	public TransitOverviewResponse getTokyoTransit(boolean refresh) {
		if (refresh) {
			transitCacheService.evictTokyoTransit();
		}
		return transitCacheService.getCachedTokyoTransit();
	}
}
