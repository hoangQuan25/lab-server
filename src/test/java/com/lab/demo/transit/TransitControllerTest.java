package com.lab.demo.transit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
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

	@MockitoBean
	private TransitGateway transitGateway;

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
}
