package com.lab.demo.transit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "app.transit.api-key=test-odpt-key")
@SuppressWarnings("null")
class TransitControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private CacheManager cacheManager;

	@MockitoBean
	private TransitGateway transitGateway;

	@BeforeEach
	void clearCaches() {
		for (String name : cacheManager.getCacheNames()) {
			Cache cache = cacheManager.getCache(name);
			if (cache != null) {
				cache.clear();
			}
		}
	}

	@Test
	void transitEndpointRejectsUnauthenticatedRequests() throws Exception {
		mockMvc.perform(get("/api/v1/transit/tokyo"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status", is(401)));
	}

	@Test
	void returnsAllThirteenTokyoLinesAndSupportsRefresh() throws Exception {
		when(transitGateway.fetchTrainInformation("odpt.Operator:TokyoMetro", "test-odpt-key"))
				.thenReturn(List.of(
						new TransitGateway.OdptTrainInfo(
								"odpt.Railway:TokyoMetro.Ginza",
								"odpt.Operator:TokyoMetro",
								"遅延",
								"Delay",
								"人身事故の影響で一部列車に遅れが出ています。",
								"Some trains are delayed.",
								"2026-12-06T23:45:00+09:00"
						)
				));
		when(transitGateway.fetchTrainInformation("odpt.Operator:Toei", "test-odpt-key"))
				.thenReturn(List.of());

		mockMvc.perform(get("/api/v1/transit/tokyo")
						.with(jwt().jwt(b -> b.subject("transit-user"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.configured", is(true)))
				.andExpect(jsonPath("$.lines", hasSize(13)))
				.andExpect(jsonPath("$.lines[0].code", is("G")))
				.andExpect(jsonPath("$.lines[0].status", is("DELAY")))
				.andExpect(jsonPath("$.lines[1].code", is("M")))
				.andExpect(jsonPath("$.lines[1].status", is("NORMAL")));

		// Second call hits cache
		mockMvc.perform(get("/api/v1/transit/tokyo")
						.with(jwt().jwt(b -> b.subject("transit-user"))))
				.andExpect(status().isOk());

		verify(transitGateway, times(1)).fetchTrainInformation("odpt.Operator:TokyoMetro", "test-odpt-key");

		// refresh=true evicts cache
		mockMvc.perform(get("/api/v1/transit/tokyo")
						.param("refresh", "true")
						.with(jwt().jwt(b -> b.subject("transit-user"))))
				.andExpect(status().isOk());

		verify(transitGateway, times(2)).fetchTrainInformation("odpt.Operator:TokyoMetro", "test-odpt-key");
	}

	@Test
	void returnsMetadataRoutesWithMetroToeiDiscountAndStationTimetable() throws Exception {
		when(transitGateway.fetchTrainInformation("odpt.Operator:TokyoMetro", "test-odpt-key"))
				.thenReturn(List.of());
		when(transitGateway.fetchTrainInformation("odpt.Operator:Toei", "test-odpt-key"))
				.thenReturn(List.of());

		when(transitGateway.fetchRailways("odpt.Operator:TokyoMetro", "test-odpt-key"))
				.thenReturn(List.of(
						new TransitGateway.OdptRailway(
								"odpt.Railway:TokyoMetro.Ginza",
								"odpt.Operator:TokyoMetro",
								"G",
								"Ginza Line",
								"銀座線",
								"odpt.RailDirection:TokyoMetro.Asakusa",
								"odpt.RailDirection:TokyoMetro.Shibuya",
								List.of(
										new TransitGateway.OdptStationOrder(1, "odpt.Station:TokyoMetro.Ginza.Shibuya", "Shibuya", "渋谷"),
										new TransitGateway.OdptStationOrder(2, "odpt.Station:TokyoMetro.Ginza.Shimbashi", "Shimbashi", "新橋")
								)
						)
				));

		when(transitGateway.fetchRailways("odpt.Operator:Toei", "test-odpt-key"))
				.thenReturn(List.of(
						new TransitGateway.OdptRailway(
								"odpt.Railway:Toei.Asakusa",
								"odpt.Operator:Toei",
								"A",
								"Asakusa Line",
								"浅草線",
								"odpt.RailDirection:Toei.Oshiage",
								"odpt.RailDirection:Toei.NishiMagome",
								List.of(
										new TransitGateway.OdptStationOrder(1, "odpt.Station:Toei.Asakusa.Shimbashi", "Shimbashi", "新橋"),
										new TransitGateway.OdptStationOrder(2, "odpt.Station:Toei.Asakusa.Asakusa", "Asakusa", "浅草")
								)
						)
				));

		when(transitGateway.fetchStations("odpt.Operator:TokyoMetro", "test-odpt-key"))
				.thenReturn(List.of(
						new TransitGateway.OdptStation(
								"odpt.Station:TokyoMetro.Ginza.Shibuya",
								"odpt.Operator:TokyoMetro",
								"odpt.Railway:TokyoMetro.Ginza",
								"G01",
								"Shibuya",
								"渋谷",
								List.of(),
								List.of()
						),
						new TransitGateway.OdptStation(
								"odpt.Station:TokyoMetro.Ginza.Shimbashi",
								"odpt.Operator:TokyoMetro",
								"odpt.Railway:TokyoMetro.Ginza",
								"G08",
								"Shimbashi",
								"新橋",
								List.of("odpt.Railway:Toei.Asakusa"),
								List.of("odpt.Station:Toei.Asakusa.Shimbashi")
						)
				));

		when(transitGateway.fetchStations("odpt.Operator:Toei", "test-odpt-key"))
				.thenReturn(List.of(
						new TransitGateway.OdptStation(
								"odpt.Station:Toei.Asakusa.Shimbashi",
								"odpt.Operator:Toei",
								"odpt.Railway:Toei.Asakusa",
								"A10",
								"Shimbashi",
								"新橋",
								List.of("odpt.Railway:TokyoMetro.Ginza"),
								List.of("odpt.Station:TokyoMetro.Ginza.Shimbashi")
						),
						new TransitGateway.OdptStation(
								"odpt.Station:Toei.Asakusa.Asakusa",
								"odpt.Operator:Toei",
								"odpt.Railway:Toei.Asakusa",
								"A18",
								"Asakusa",
								"浅草",
								List.of(),
								List.of()
						)
				));

		when(transitGateway.fetchFare(
				"odpt.Station:TokyoMetro.Ginza.Shibuya",
				"odpt.Station:TokyoMetro.Ginza.Shimbashi",
				"test-odpt-key"))
				.thenReturn(new TransitGateway.OdptFare(
						"odpt.Station:TokyoMetro.Ginza.Shibuya",
						"odpt.Station:TokyoMetro.Ginza.Shimbashi",
						178,
						180
				));

		when(transitGateway.fetchFare(
				"odpt.Station:Toei.Asakusa.Shimbashi",
				"odpt.Station:Toei.Asakusa.Asakusa",
				"test-odpt-key"))
				.thenReturn(new TransitGateway.OdptFare(
						"odpt.Station:Toei.Asakusa.Shimbashi",
						"odpt.Station:Toei.Asakusa.Asakusa",
						220,
						220
				));

		when(transitGateway.fetchStationTimetables("odpt.Station:TokyoMetro.Ginza.Shibuya", "test-odpt-key"))
				.thenReturn(List.of(
						new TransitGateway.OdptStationTimetable(
								"odpt.Railway:TokyoMetro.Ginza",
								"odpt.Station:TokyoMetro.Ginza.Shibuya",
								"odpt.RailDirection:TokyoMetro.Asakusa",
								"odpt.Calendar:Weekday",
								List.of(
										new TransitGateway.OdptTimetableEntry(
												"08:15",
												"odpt.TrainType:TokyoMetro.Local",
												List.of("odpt.Station:Toei.Asakusa.Asakusa"),
												"2"
										)
								)
						)
				));

		mockMvc.perform(get("/api/v1/transit/tokyo/metadata")
						.with(jwt().jwt(b -> b.subject("transit-user"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.configured", is(true)))
				.andExpect(jsonPath("$.stations", hasSize(3)));

		mockMvc.perform(get("/api/v1/transit/tokyo/route")
						.param("from", "shibuya")
						.param("to", "asakusa")
						.with(jwt().jwt(b -> b.subject("transit-user"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.configured", is(true)))
				.andExpect(jsonPath("$.routes", hasSize(1)))
				.andExpect(jsonPath("$.routes[0].transferCount", is(1)))
				.andExpect(jsonPath("$.routes[0].fareIc", is(328)))
				.andExpect(jsonPath("$.routes[0].fareTicket", is(330)))
				.andExpect(jsonPath("$.routes[0].transferDiscountApplied", is(true)))
				.andExpect(jsonPath("$.routes[0].segments", hasSize(2)));

		mockMvc.perform(get("/api/v1/transit/tokyo/route")
						.param("from", "shibuya")
						.param("to", "shibuya")
						.with(jwt().jwt(b -> b.subject("transit-user"))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status", is(400)));

		mockMvc.perform(get("/api/v1/transit/tokyo/stations/shibuya/timetable")
						.with(jwt().jwt(b -> b.subject("transit-user"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.configured", is(true)))
				.andExpect(jsonPath("$.station.hubId", is("shibuya")))
				.andExpect(jsonPath("$.groups", hasSize(1)))
				.andExpect(jsonPath("$.groups[0].upcomingTrains[0].trainType", is("Local")))
				.andExpect(jsonPath("$.groups[0].upcomingTrains[0].platform", is("2")));
	}
}
