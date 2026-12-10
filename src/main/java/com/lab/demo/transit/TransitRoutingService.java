package com.lab.demo.transit;

import com.lab.demo.transit.TransitMetadataCacheService.GraphEdge;
import com.lab.demo.transit.TransitMetadataCacheService.StationNode;
import com.lab.demo.transit.TransitMetadataCacheService.TokyoNetworkGraph;
import com.lab.demo.transit.TransitNetworkRegistry.LineDef;
import com.lab.demo.transit.dto.TransitLineStatusDto;
import com.lab.demo.transit.dto.TransitMetadataResponse.StationHubDto;
import com.lab.demo.transit.dto.TransitOverviewResponse;
import com.lab.demo.transit.dto.TransitRouteResponse;
import com.lab.demo.transit.dto.TransitRouteResponse.RouteOptionDto;
import com.lab.demo.transit.dto.TransitRouteResponse.RouteSegmentDto;
import com.lab.demo.transit.dto.TransitRouteResponse.StationNodeDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TransitRoutingService {

	private static final int MINUTES_PER_STOP = 2;
	private static final int FASTEST_TRANSFER_PENALTY = 5;
	private static final int FEWEST_TRANSFERS_PENALTY = 30;
	private static final int METRO_TOEI_TRANSFER_DISCOUNT = 70;

	private final TransitMetadataCacheService metadataCacheService;
	private final TransitCacheService transitCacheService;
	private final TransitFareCacheService fareCacheService;

	private record QueueEntry(String stationId, int cost) implements Comparable<QueueEntry> {
		@Override
		public int compareTo(QueueEntry other) {
			return Integer.compare(this.cost, other.cost);
		}
	}

	private record RawSegment(
			String railwayId,
			List<StationNode> nodes
	) {
	}

	public TransitRouteResponse findRoutes(String fromHubId, String toHubId) {
		if (fromHubId == null || fromHubId.isBlank() || toHubId == null || toHubId.isBlank()) {
			throw new IllegalArgumentException("Vui lòng chọn cả ga đi và ga đến.");
		}
		if (fromHubId.equals(toHubId)) {
			throw new IllegalArgumentException("Ga đi và ga đến không được trùng nhau.");
		}

		TokyoNetworkGraph graph = metadataCacheService.getTokyoNetworkGraph();
		if (!graph.configured()) {
			return new TransitRouteResponse(false, null, null, List.of());
		}

		StationHubDto fromHub = graph.hubsById().get(fromHubId);
		StationHubDto toHub = graph.hubsById().get(toHubId);
		if (fromHub == null || toHub == null) {
			throw new IllegalArgumentException("Không tìm thấy ga đã chọn trong mạng lưới Tokyo Metro / Toei.");
		}

		TransitOverviewResponse overview = transitCacheService.getCachedTokyoTransit();
		Map<String, TransitLineStatusDto> statusByCode = new HashMap<>();
		for (TransitLineStatusDto line : overview.lines()) {
			statusByCode.put(line.code(), line);
		}

		List<RouteOptionDto> options = new ArrayList<>();
		Set<String> seenSignatures = new HashSet<>();

		List<StationNode> fastestPath = runDijkstra(graph, fromHubId, toHubId, FASTEST_TRANSFER_PENALTY);
		if (!fastestPath.isEmpty()) {
			RouteOptionDto fastest = buildRouteOption("Nhanh nhất", fastestPath, graph, statusByCode);
			seenSignatures.add(buildSignature(fastest));
			options.add(fastest);
		}

		List<StationNode> fewestTransfersPath = runDijkstra(graph, fromHubId, toHubId, FEWEST_TRANSFERS_PENALTY);
		if (!fewestTransfersPath.isEmpty()) {
			RouteOptionDto fewest = buildRouteOption("Ít chuyển tuyến nhất", fewestTransfersPath, graph, statusByCode);
			if (seenSignatures.add(buildSignature(fewest))) {
				options.add(fewest);
			}
		}

		return new TransitRouteResponse(
				true,
				new StationNodeDto(fromHub.hubId(), fromHub.name(), fromHub.nameJa(), String.join("/", fromHub.codes())),
				new StationNodeDto(toHub.hubId(), toHub.name(), toHub.nameJa(), String.join("/", toHub.codes())),
				options
		);
	}

	private List<StationNode> runDijkstra(
			TokyoNetworkGraph graph,
			String fromHubId,
			String toHubId,
			int transferPenaltyMinutes
	) {
		List<StationNode> startNodes = graph.nodesByHubId().getOrDefault(fromHubId, List.of());
		if (startNodes.isEmpty()) {
			return List.of();
		}

		Map<String, Integer> dist = new HashMap<>();
		Map<String, String> prev = new HashMap<>();
		PriorityQueue<QueueEntry> pq = new PriorityQueue<>();

		for (StationNode start : startNodes) {
			dist.put(start.stationId(), 0);
			pq.add(new QueueEntry(start.stationId(), 0));
		}

		String reachedTargetId = null;
		while (!pq.isEmpty()) {
			QueueEntry current = pq.poll();
			if (current.cost() > dist.getOrDefault(current.stationId(), Integer.MAX_VALUE)) {
				continue;
			}

			StationNode currentNode = graph.nodesByStationId().get(current.stationId());
			if (currentNode != null && currentNode.hubId().equals(toHubId)) {
				reachedTargetId = current.stationId();
				break;
			}

			for (GraphEdge edge : graph.adjacency().getOrDefault(current.stationId(), List.of())) {
				int stepCost = edge.transfer() ? transferPenaltyMinutes : MINUTES_PER_STOP;
				int nextCost = current.cost() + stepCost;
				if (nextCost < dist.getOrDefault(edge.targetStationId(), Integer.MAX_VALUE)) {
					dist.put(edge.targetStationId(), nextCost);
					prev.put(edge.targetStationId(), current.stationId());
					pq.add(new QueueEntry(edge.targetStationId(), nextCost));
				}
			}
		}

		if (reachedTargetId == null) {
			return List.of();
		}

		List<StationNode> path = new ArrayList<>();
		String cursor = reachedTargetId;
		while (cursor != null) {
			path.add(graph.nodesByStationId().get(cursor));
			cursor = prev.get(cursor);
		}
		Collections.reverse(path);
		return path;
	}

	private RouteOptionDto buildRouteOption(
			String label,
			List<StationNode> path,
			TokyoNetworkGraph graph,
			Map<String, TransitLineStatusDto> statusByCode
	) {
		List<RawSegment> rawSegments = groupIntoRawSegments(path);
		List<RouteSegmentDto> segments = new ArrayList<>();

		int totalStops = 0;
		boolean hasDelayed = false;

		for (RawSegment raw : rawSegments) {
			List<StationNode> nodes = raw.nodes();
			if (nodes.size() < 2) {
				continue;
			}
			LineDef def = TransitNetworkRegistry.BY_RAILWAY_ID.get(raw.railwayId());
			TransitLineStatusDto statusDto = statusByCode.get(def.code());
			TransitStatus status = statusDto != null ? statusDto.status() : TransitStatus.NORMAL;
			String statusLabel = statusDto != null ? statusDto.statusLabel() : "Bình thường";
			if (status == TransitStatus.DELAY || status == TransitStatus.SUSPENDED) {
				hasDelayed = true;
			}

			StationNode first = nodes.getFirst();
			StationNode last = nodes.getLast();
			int stops = nodes.size() - 1;
			totalStops += stops;

			List<StationNodeDto> intermediates = nodes.subList(1, nodes.size() - 1).stream()
					.map(this::toStationNodeDto)
					.toList();

			segments.add(new RouteSegmentDto(
					def.code(),
					def.name(),
					def.nameJa(),
					def.operator(),
					def.color(),
					status,
					statusLabel,
					resolveDirectionLabel(raw.railwayId(), first, last, graph),
					toStationNodeDto(first),
					toStationNodeDto(last),
					stops,
					stops * MINUTES_PER_STOP,
					intermediates
			));
		}

		int transferCount = Math.max(0, segments.size() - 1);
		int totalMinutes = (totalStops * MINUTES_PER_STOP) + (transferCount * FASTEST_TRANSFER_PENALTY);

		FareSummary fareSummary = calculateFare(rawSegments);

		return new RouteOptionDto(
				label,
				totalMinutes,
				transferCount,
				fareSummary.fareIc(),
				fareSummary.fareTicket(),
				fareSummary.discountApplied(),
				fareSummary.note(),
				hasDelayed,
				segments
		);
	}

	private List<RawSegment> groupIntoRawSegments(List<StationNode> path) {
		List<RawSegment> segments = new ArrayList<>();
		List<StationNode> currentNodes = new ArrayList<>();
		String currentRailway = null;

		for (StationNode node : path) {
			if (currentRailway == null || !currentRailway.equals(node.railwayId())) {
				if (currentNodes.size() >= 2) {
					segments.add(new RawSegment(currentRailway, List.copyOf(currentNodes)));
				}
				currentRailway = node.railwayId();
				currentNodes = new ArrayList<>();
			}
			currentNodes.add(node);
		}
		if (currentNodes.size() >= 2) {
			segments.add(new RawSegment(currentRailway, List.copyOf(currentNodes)));
		}
		return segments;
	}

	private String resolveDirectionLabel(
			String railwayId,
			StationNode from,
			StationNode to,
			TokyoNetworkGraph graph
	) {
		List<StationNode> lineOrder = graph.orderedStationsByRailwayId().getOrDefault(railwayId, List.of());
		if (lineOrder.isEmpty()) {
			return "Hướng " + to.nameEn();
		}
		StationNode terminal = to.orderIndex() >= from.orderIndex()
				? lineOrder.getLast()
				: lineOrder.getFirst();
		return "Hướng " + terminal.nameEn() + " (" + terminal.nameJa() + ")";
	}

	private record FareSummary(Integer fareIc, Integer fareTicket, boolean discountApplied, String note) {
	}

	private FareSummary calculateFare(List<RawSegment> rawSegments) {
		List<RawSegment> nonEmpty = rawSegments.stream().filter(s -> s.nodes().size() >= 2).toList();
		if (nonEmpty.isEmpty()) {
			return new FareSummary(null, null, false, null);
		}

		// Group consecutive segments by operator to look up operator-level fares
		List<List<RawSegment>> operatorRuns = new ArrayList<>();
		List<RawSegment> currentRun = new ArrayList<>();
		String currentOp = null;

		for (RawSegment seg : nonEmpty) {
			String op = TransitNetworkRegistry.BY_RAILWAY_ID.get(seg.railwayId()).operator();
			if (currentOp == null || !currentOp.equals(op)) {
				if (!currentRun.isEmpty()) {
					operatorRuns.add(currentRun);
				}
				currentOp = op;
				currentRun = new ArrayList<>();
			}
			currentRun.add(seg);
		}
		if (!currentRun.isEmpty()) {
			operatorRuns.add(currentRun);
		}

		int totalIc = 0;
		int totalTicket = 0;
		boolean allIcFound = true;
		boolean allTicketFound = true;

		for (List<RawSegment> run : operatorRuns) {
			String fromId = run.getFirst().nodes().getFirst().stationId();
			String toId = run.getLast().nodes().getLast().stationId();
			Optional<TransitGateway.OdptFare> fareOpt = fareCacheService.getFare(fromId, toId);
			if (fareOpt.isEmpty()) {
				allIcFound = false;
				allTicketFound = false;
				break;
			}
			TransitGateway.OdptFare fare = fareOpt.get();
			if (fare.icCardFare() != null) {
				totalIc += fare.icCardFare();
			} else {
				allIcFound = false;
			}
			if (fare.ticketFare() != null) {
				totalTicket += fare.ticketFare();
			} else {
				allTicketFound = false;
			}
		}

		boolean hasMetroAndToei = operatorRuns.size() >= 2 && hasOperatorTransition(operatorRuns);
		if (!allIcFound && !allTicketFound) {
			return new FareSummary(null, null, false, "Không lấy được bảng giá ODPT cho tuyến này.");
		}

		Integer finalIc = allIcFound
				? Math.max(0, totalIc - (hasMetroAndToei ? METRO_TOEI_TRANSFER_DISCOUNT : 0))
				: null;
		Integer finalTicket = allTicketFound
				? Math.max(0, totalTicket - (hasMetroAndToei ? METRO_TOEI_TRANSFER_DISCOUNT : 0))
				: null;

		String note = hasMetroAndToei
				? "Đã áp dụng giảm giá nối tuyến Metro ↔ Toei ¥70 (thẻ IC / vé nối tuyến 連絡きっぷ)."
				: "Giá vé tham khảo từ ODPT theo chặng.";

		return new FareSummary(finalIc, finalTicket, hasMetroAndToei, note);
	}

	private boolean hasOperatorTransition(List<List<RawSegment>> operatorRuns) {
		boolean sawMetro = false;
		boolean sawToei = false;
		for (List<RawSegment> run : operatorRuns) {
			String op = TransitNetworkRegistry.BY_RAILWAY_ID.get(run.getFirst().railwayId()).operator();
			if ("Tokyo Metro".equals(op)) {
				sawMetro = true;
			} else if ("Toei".equals(op)) {
				sawToei = true;
			}
		}
		return sawMetro && sawToei;
	}

	private StationNodeDto toStationNodeDto(StationNode node) {
		return new StationNodeDto(node.hubId(), node.nameEn(), node.nameJa(), node.stationCode());
	}

	private String buildSignature(RouteOptionDto option) {
		Map<String, String> uniq = new LinkedHashMap<>();
		StringBuilder sb = new StringBuilder();
		for (RouteSegmentDto seg : option.segments()) {
			sb.append(seg.lineCode())
					.append(':')
					.append(seg.fromStation().hubId())
					.append("->")
					.append(seg.toStation().hubId())
					.append('|');
			uniq.putIfAbsent(seg.lineCode(), seg.lineName());
		}
		return sb.toString();
	}
}
