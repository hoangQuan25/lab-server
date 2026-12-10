package com.lab.demo.transit;

import com.lab.demo.config.CacheConfig;
import com.lab.demo.transit.TransitNetworkRegistry.LineDef;
import com.lab.demo.transit.dto.TransitMetadataResponse;
import com.lab.demo.transit.dto.TransitMetadataResponse.LineBadgeDto;
import com.lab.demo.transit.dto.TransitMetadataResponse.LineStationDto;
import com.lab.demo.transit.dto.TransitMetadataResponse.StationHubDto;
import com.lab.demo.transit.dto.TransitMetadataResponse.StationLineRefDto;
import com.lab.demo.transit.dto.TransitMetadataResponse.TransitLineDetailDto;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TransitMetadataCacheService {

	private final TransitGateway transitGateway;
	private final TransitProperties transitProperties;

	public record StationNode(
			String stationId,
			String hubId,
			String railwayId,
			int orderIndex,
			String stationCode,
			String nameEn,
			String nameJa
	) {
	}

	public record GraphEdge(
			String targetStationId,
			boolean transfer
	) {
	}

	public record TokyoNetworkGraph(
			boolean configured,
			TransitMetadataResponse metadata,
			Map<String, StationNode> nodesByStationId,
			Map<String, List<StationNode>> nodesByHubId,
			Map<String, StationHubDto> hubsById,
			Map<String, List<GraphEdge>> adjacency,
			Map<String, List<StationNode>> orderedStationsByRailwayId
	) {
	}

	@Cacheable(cacheNames = CacheConfig.TRANSIT_METADATA_CACHE, key = "'tokyo-metadata'")
	public TokyoNetworkGraph getTokyoNetworkGraph() {
		String apiKey = transitProperties.getApiKey() == null ? "" : transitProperties.getApiKey().trim();
		if (apiKey.isEmpty()) {
			return new TokyoNetworkGraph(
					false,
					new TransitMetadataResponse(false, List.of(), List.of()),
					Map.of(),
					Map.of(),
					Map.of(),
					Map.of(),
					Map.of()
			);
		}

		List<TransitGateway.OdptRailway> railways = new ArrayList<>();
		railways.addAll(transitGateway.fetchRailways(TransitNetworkRegistry.OPERATOR_TOKYO_METRO, apiKey));
		railways.addAll(transitGateway.fetchRailways(TransitNetworkRegistry.OPERATOR_TOEI, apiKey));

		List<TransitGateway.OdptStation> stations = new ArrayList<>();
		stations.addAll(transitGateway.fetchStations(TransitNetworkRegistry.OPERATOR_TOKYO_METRO, apiKey));
		stations.addAll(transitGateway.fetchStations(TransitNetworkRegistry.OPERATOR_TOEI, apiKey));

		return buildGraph(railways, stations);
	}

	private TokyoNetworkGraph buildGraph(
			List<TransitGateway.OdptRailway> railways,
			List<TransitGateway.OdptStation> stations
	) {
		Map<String, TransitGateway.OdptRailway> railwayMap = new HashMap<>();
		for (TransitGateway.OdptRailway railway : railways) {
			if (railway.railwayId() != null) {
				railwayMap.putIfAbsent(railway.railwayId(), railway);
			}
		}

		Map<String, TransitGateway.OdptStation> stationMetaMap = new HashMap<>();
		for (TransitGateway.OdptStation station : stations) {
			if (station.stationId() != null) {
				stationMetaMap.putIfAbsent(station.stationId(), station);
			}
		}

		// Map groupKey (nameJa or fallback nameEn) -> hubId
		Map<String, String> groupKeyToHubId = new LinkedHashMap<>();
		Set<String> usedHubIds = new LinkedHashSet<>();

		Map<String, StationNode> nodesByStationId = new LinkedHashMap<>();
		Map<String, List<StationNode>> nodesByHubId = new LinkedHashMap<>();
		Map<String, List<StationNode>> orderedStationsByRailway = new LinkedHashMap<>();

		for (LineDef def : TransitNetworkRegistry.TOKYO_LINES) {
			TransitGateway.OdptRailway railway = railwayMap.get(def.railwayId());
			if (railway == null || railway.stationOrders() == null) {
				orderedStationsByRailway.put(def.railwayId(), List.of());
				continue;
			}

			List<TransitGateway.OdptStationOrder> sortedOrders = railway.stationOrders().stream()
					.sorted(Comparator.comparingInt(TransitGateway.OdptStationOrder::index))
					.toList();

			List<StationNode> lineNodes = new ArrayList<>();
			for (TransitGateway.OdptStationOrder order : sortedOrders) {
				TransitGateway.OdptStation meta = stationMetaMap.get(order.stationId());
				String nameEn = firstNonBlank(order.titleEn(), meta != null ? meta.titleEn() : null, extractNameFromId(order.stationId()));
				String nameJa = firstNonBlank(order.titleJa(), meta != null ? meta.titleJa() : null, nameEn);
				String stationCode = meta != null && meta.stationCode() != null ? meta.stationCode() : "";

				String groupKey = nameJa.trim();
				String hubId = groupKeyToHubId.computeIfAbsent(groupKey, k -> allocateHubId(nameEn, usedHubIds));

				StationNode node = new StationNode(
						order.stationId(),
						hubId,
						def.railwayId(),
						order.index(),
						stationCode,
						nameEn,
						nameJa
				);
				nodesByStationId.put(node.stationId(), node);
				nodesByHubId.computeIfAbsent(hubId, k -> new ArrayList<>()).add(node);
				lineNodes.add(node);
			}
			orderedStationsByRailway.put(def.railwayId(), List.copyOf(lineNodes));
		}

		// Build adjacency list: line edges + hub transfers + ODPT connectingStation transfers
		Map<String, List<GraphEdge>> adjacency = new LinkedHashMap<>();
		for (String stationId : nodesByStationId.keySet()) {
			adjacency.put(stationId, new ArrayList<>());
		}

		for (List<StationNode> lineNodes : orderedStationsByRailway.values()) {
			for (int i = 0; i < lineNodes.size() - 1; i++) {
				StationNode a = lineNodes.get(i);
				StationNode b = lineNodes.get(i + 1);
				adjacency.get(a.stationId()).add(new GraphEdge(b.stationId(), false));
				adjacency.get(b.stationId()).add(new GraphEdge(a.stationId(), false));
			}
		}

		for (List<StationNode> hubNodes : nodesByHubId.values()) {
			for (int i = 0; i < hubNodes.size(); i++) {
				for (int j = i + 1; j < hubNodes.size(); j++) {
					StationNode a = hubNodes.get(i);
					StationNode b = hubNodes.get(j);
					addTransferEdge(adjacency, a.stationId(), b.stationId());
				}
			}
		}

		for (StationNode node : nodesByStationId.values()) {
			TransitGateway.OdptStation meta = stationMetaMap.get(node.stationId());
			if (meta == null || meta.connectingStations() == null) {
				continue;
			}
			for (String connectedId : meta.connectingStations()) {
				if (nodesByStationId.containsKey(connectedId) && !connectedId.equals(node.stationId())) {
					addTransferEdge(adjacency, node.stationId(), connectedId);
				}
			}
		}

		// Build StationHubDto list
		Map<String, StationHubDto> hubsById = new LinkedHashMap<>();
		List<StationHubDto> hubDtos = new ArrayList<>();
		for (Map.Entry<String, List<StationNode>> entry : nodesByHubId.entrySet()) {
			String hubId = entry.getKey();
			List<StationNode> hubNodes = entry.getValue();
			StationNode primary = hubNodes.getFirst();

			List<String> codes = hubNodes.stream()
					.map(StationNode::stationCode)
					.filter(code -> !code.isBlank())
					.distinct()
					.toList();

			List<StationLineRefDto> lineRefs = hubNodes.stream()
					.map(n -> {
						LineDef def = TransitNetworkRegistry.BY_RAILWAY_ID.get(n.railwayId());
						return new StationLineRefDto(
								def.code(),
								def.name(),
								def.nameJa(),
								def.operator(),
								def.color(),
								n.stationId(),
								n.stationCode()
						);
					})
					.toList();

			StationHubDto hubDto = new StationHubDto(hubId, primary.nameEn(), primary.nameJa(), codes, lineRefs);
			hubsById.put(hubId, hubDto);
			hubDtos.add(hubDto);
		}
		hubDtos.sort(Comparator.comparing(StationHubDto::name));

		// Build TransitLineDetailDto list
		List<TransitLineDetailDto> lineDetails = new ArrayList<>();
		for (LineDef def : TransitNetworkRegistry.TOKYO_LINES) {
			List<StationNode> lineNodes = orderedStationsByRailway.getOrDefault(def.railwayId(), List.of());
			List<LineStationDto> stationDtos = lineNodes.stream()
					.map(node -> {
						List<LineBadgeDto> connecting = nodesByHubId.getOrDefault(node.hubId(), List.of()).stream()
								.filter(other -> !other.railwayId().equals(def.railwayId()))
								.map(other -> TransitNetworkRegistry.BY_RAILWAY_ID.get(other.railwayId()))
								.map(otherDef -> new LineBadgeDto(
										otherDef.code(),
										otherDef.name(),
										otherDef.nameJa(),
										otherDef.operator(),
										otherDef.color()
								))
								.toList();
						return new LineStationDto(
								node.stationId(),
								node.hubId(),
								node.stationCode(),
								node.nameEn(),
								node.nameJa(),
								connecting
						);
					})
					.toList();
			lineDetails.add(new TransitLineDetailDto(
					def.code(),
					def.name(),
					def.nameJa(),
					def.operator(),
					def.color(),
					stationDtos
			));
		}

		TransitMetadataResponse metadata = new TransitMetadataResponse(true, lineDetails, hubDtos);
		return new TokyoNetworkGraph(
				true,
				metadata,
				Map.copyOf(nodesByStationId),
				Map.copyOf(nodesByHubId),
				Map.copyOf(hubsById),
				Map.copyOf(adjacency),
				Map.copyOf(orderedStationsByRailway)
		);
	}

	private void addTransferEdge(Map<String, List<GraphEdge>> adjacency, String stationA, String stationB) {
		List<GraphEdge> edgesA = adjacency.get(stationA);
		if (edgesA.stream().noneMatch(e -> e.targetStationId().equals(stationB))) {
			edgesA.add(new GraphEdge(stationB, true));
		}
		List<GraphEdge> edgesB = adjacency.get(stationB);
		if (edgesB.stream().noneMatch(e -> e.targetStationId().equals(stationA))) {
			edgesB.add(new GraphEdge(stationA, true));
		}
	}

	private String allocateHubId(String nameEn, Set<String> usedHubIds) {
		String base = nameEn.toLowerCase(Locale.ROOT)
				.replaceAll("[^a-z0-9]+", "-")
				.replaceAll("^-+|-+$", "");
		if (base.isEmpty()) {
			base = "station";
		}
		String candidate = base;
		int suffix = 2;
		while (!usedHubIds.add(candidate)) {
			candidate = base + "-" + suffix++;
		}
		return candidate;
	}

	private String extractNameFromId(String stationId) {
		if (stationId == null) {
			return "Unknown";
		}
		int idx = stationId.lastIndexOf('.');
		return idx >= 0 ? stationId.substring(idx + 1) : stationId;
	}

	private String firstNonBlank(String a, String b, String c) {
		if (a != null && !a.isBlank()) {
			return a;
		}
		if (b != null && !b.isBlank()) {
			return b;
		}
		return c;
	}
}
