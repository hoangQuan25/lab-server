package com.lab.demo.transit;

import com.lab.demo.config.CacheConfig;
import com.lab.demo.transit.TransitNetworkRegistry.LineDef;
import com.lab.demo.transit.dto.TransitLineStatusDto;
import com.lab.demo.transit.dto.TransitOverviewResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TransitCacheService {

	private final TransitGateway transitGateway;
	private final TransitProperties transitProperties;

	@Cacheable(cacheNames = CacheConfig.TRANSIT_CACHE, key = "'tokyo'")
	public TransitOverviewResponse getCachedTokyoTransit() {
		String apiKey = transitProperties.getApiKey() == null ? "" : transitProperties.getApiKey().trim();
		if (apiKey.isEmpty()) {
			return new TransitOverviewResponse(false, Instant.now(), buildUnconfiguredLines());
		}

		List<TransitGateway.OdptTrainInfo> combined = new ArrayList<>();
		combined.addAll(transitGateway.fetchTrainInformation(TransitNetworkRegistry.OPERATOR_TOKYO_METRO, apiKey));
		combined.addAll(transitGateway.fetchTrainInformation(TransitNetworkRegistry.OPERATOR_TOEI, apiKey));

		Map<String, TransitGateway.OdptTrainInfo> byRailway = new LinkedHashMap<>();
		for (TransitGateway.OdptTrainInfo info : combined) {
			if (info.railwayId() != null) {
				byRailway.putIfAbsent(info.railwayId(), info);
			}
		}

		List<TransitLineStatusDto> lines = TransitNetworkRegistry.TOKYO_LINES.stream()
				.map(def -> toDto(def, byRailway.get(def.railwayId())))
				.toList();

		return new TransitOverviewResponse(true, Instant.now(), lines);
	}

	@CacheEvict(cacheNames = CacheConfig.TRANSIT_CACHE, key = "'tokyo'")
	public void evictTokyoTransit() {
		// Cache eviction handled by Spring Cache annotation.
	}

	private List<TransitLineStatusDto> buildUnconfiguredLines() {
		return TransitNetworkRegistry.TOKYO_LINES.stream()
				.map(def -> new TransitLineStatusDto(
						def.code(),
						def.name(),
						def.nameJa(),
						def.operator(),
						def.color(),
						TransitStatus.UNKNOWN,
						"Chưa cấu hình API key",
						"Chưa cấu hình ODPT_API_KEY trên server.",
						"ODPT_API_KEY is not configured on the server.",
						null
				))
				.toList();
	}

	private TransitLineStatusDto toDto(LineDef def, TransitGateway.OdptTrainInfo info) {
		if (info == null) {
			return new TransitLineStatusDto(
					def.code(),
					def.name(),
					def.nameJa(),
					def.operator(),
					def.color(),
					TransitStatus.NORMAL,
					"Bình thường",
					"現在、平常どおり運転しています。",
					"Operating on schedule.",
					null
			);
		}

		TransitStatus status = resolveStatus(info.statusJa(), info.textJa());
		String statusLabel = switch (status) {
			case NORMAL -> "Bình thường";
			case DELAY -> "Trễ chuyến";
			case SUSPENDED -> "Tạm dừng";
			case UNKNOWN -> "Không rõ";
		};

		return new TransitLineStatusDto(
				def.code(),
				def.name(),
				def.nameJa(),
				def.operator(),
				def.color(),
				status,
				statusLabel,
				info.textJa(),
				info.textEn(),
				info.updatedAt()
		);
	}

	private TransitStatus resolveStatus(String statusJa, String textJa) {
		String combined = (statusJa == null ? "" : statusJa) + " " + (textJa == null ? "" : textJa);
		if (combined.contains("見合わせ") || combined.contains("運休")) {
			return TransitStatus.SUSPENDED;
		}
		if (combined.contains("遅延") || combined.contains("遅れ") || combined.contains("直通運転中止") || combined.contains("ダイヤ乱れ")) {
			return TransitStatus.DELAY;
		}
		if (combined.contains("平常") || combined.isBlank()) {
			return TransitStatus.NORMAL;
		}
		return TransitStatus.DELAY;
	}
}
