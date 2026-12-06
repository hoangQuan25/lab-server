package com.lab.demo.currency;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Map;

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
@SuppressWarnings("null")
class CurrencyControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private CurrencyGateway currencyGateway;

	@Test
	void currencyEndpointRejectsUnauthenticatedRequests() throws Exception {
		mockMvc.perform(get("/api/v1/currency/rate"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status", is(401)));
	}

	@Test
	void returnsExchangeRateAndSupportsRefresh() throws Exception {
		when(currencyGateway.fetchLatestRates("JPY"))
				.thenReturn(new CurrencyGateway.BaseRatesResult(
						"JPY",
						Map.of("VND", 165.5, "USD", 0.0066),
						Instant.parse("2026-12-06T12:00:00Z"),
						"Sun, 06 Dec 2026 00:00:00 +0000"
				));

		mockMvc.perform(get("/api/v1/currency/rate")
						.param("from", "jpy")
						.param("to", "vnd")
						.with(jwt().jwt(b -> b.subject("currency-user"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.base", is("JPY")))
				.andExpect(jsonPath("$.target", is("VND")))
				.andExpect(jsonPath("$.rate", is(165.5)));

		// Second call without refresh hits cache
		mockMvc.perform(get("/api/v1/currency/rate")
						.param("from", "JPY")
						.param("to", "USD")
						.with(jwt().jwt(b -> b.subject("currency-user"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.rate", is(0.0066)));

		verify(currencyGateway, times(1)).fetchLatestRates("JPY");

		// Call with refresh=true evicts cache and fetches again
		mockMvc.perform(get("/api/v1/currency/rate")
						.param("from", "JPY")
						.param("to", "VND")
						.param("refresh", "true")
						.with(jwt().jwt(b -> b.subject("currency-user"))))
				.andExpect(status().isOk());

		verify(currencyGateway, times(2)).fetchLatestRates("JPY");
	}

	@Test
	void rejectsInvalidCurrencyCode() throws Exception {
		mockMvc.perform(get("/api/v1/currency/rate")
						.param("from", "INVALID")
						.param("to", "VND")
						.with(jwt().jwt(b -> b.subject("currency-user"))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status", is(400)));
	}
}
