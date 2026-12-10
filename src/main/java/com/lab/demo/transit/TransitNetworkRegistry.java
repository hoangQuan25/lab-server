package com.lab.demo.transit;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TransitNetworkRegistry {

	public static final String OPERATOR_TOKYO_METRO = "odpt.Operator:TokyoMetro";
	public static final String OPERATOR_TOEI = "odpt.Operator:Toei";

	public record LineDef(
			String railwayId,
			String code,
			String name,
			String nameJa,
			String operator,
			String color
	) {
	}

	public static final List<LineDef> TOKYO_LINES = List.of(
			new LineDef("odpt.Railway:TokyoMetro.Ginza", "G", "Ginza Line", "銀座線", "Tokyo Metro", "#FF9500"),
			new LineDef("odpt.Railway:TokyoMetro.Marunouchi", "M", "Marunouchi Line", "丸ノ内線", "Tokyo Metro", "#F62E36"),
			new LineDef("odpt.Railway:TokyoMetro.Hibiya", "H", "Hibiya Line", "日比谷線", "Tokyo Metro", "#B5B5AC"),
			new LineDef("odpt.Railway:TokyoMetro.Tozai", "T", "Tozai Line", "東西線", "Tokyo Metro", "#009BBF"),
			new LineDef("odpt.Railway:TokyoMetro.Chiyoda", "C", "Chiyoda Line", "千代田線", "Tokyo Metro", "#00BB85"),
			new LineDef("odpt.Railway:TokyoMetro.Yurakucho", "Y", "Yurakucho Line", "有楽町線", "Tokyo Metro", "#C1A470"),
			new LineDef("odpt.Railway:TokyoMetro.Hanzomon", "Z", "Hanzomon Line", "半蔵門線", "Tokyo Metro", "#8F76D6"),
			new LineDef("odpt.Railway:TokyoMetro.Namboku", "N", "Namboku Line", "南北線", "Tokyo Metro", "#00AC9B"),
			new LineDef("odpt.Railway:TokyoMetro.Fukutoshin", "F", "Fukutoshin Line", "副都心線", "Tokyo Metro", "#9C5E31"),
			new LineDef("odpt.Railway:Toei.Asakusa", "A", "Asakusa Line", "浅草線", "Toei", "#EC6E65"),
			new LineDef("odpt.Railway:Toei.Mita", "I", "Mita Line", "三田線", "Toei", "#0067B0"),
			new LineDef("odpt.Railway:Toei.Shinjuku", "S", "Shinjuku Line", "新宿線", "Toei", "#B0BF1E"),
			new LineDef("odpt.Railway:Toei.Oedo", "E", "Oedo Line", "大江戸線", "Toei", "#CE045B")
	);

	public static final Map<String, LineDef> BY_RAILWAY_ID;

	static {
		Map<String, LineDef> byRailway = new LinkedHashMap<>();
		for (LineDef def : TOKYO_LINES) {
			byRailway.put(def.railwayId(), def);
		}
		BY_RAILWAY_ID = Map.copyOf(byRailway);
	}

	private TransitNetworkRegistry() {
	}
}
