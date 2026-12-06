package com.lab.demo.currency;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.lab.demo.exception.ExternalServiceException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Component
public class HttpCurrencyGateway implements CurrencyGateway {

	private final RestClient restClient;

	public HttpCurrencyGateway(CurrencyProperties properties) {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(properties.getConnectTimeoutMs());
		requestFactory.setReadTimeout(properties.getReadTimeoutMs());

		this.restClient = RestClient.builder()
				.baseUrl(Objects.requireNonNull(properties.getBaseUrl()))
				.requestFactory(requestFactory)
				.build();
	}

	@Override
	public BaseRatesResult fetchLatestRates(String baseCurrency) {
		try {
			ExchangeRateApiResponse body = restClient.get()
					.uri("/v6/latest/{base}", baseCurrency)
					.retrieve()
					.body(ExchangeRateApiResponse.class);

			if (body == null || !"success".equalsIgnoreCase(body.result()) || body.rates() == null) {
				throw new ExternalServiceException("Không thể lấy dữ liệu tỷ giá từ nhà cung cấp.");
			}

			String baseCode = StringUtils.hasText(body.baseCode()) ? body.baseCode() : baseCurrency;
			return new BaseRatesResult(
					baseCode,
					body.rates(),
					Instant.now(),
					body.timeLastUpdateUtc()
			);
		} catch (ExternalServiceException ex) {
			throw ex;
		} catch (Exception ex) {
			log.warn("Failed to fetch exchange rates for base={}: {}", baseCurrency, ex.getMessage());
			throw new ExternalServiceException("Không thể kết nối dịch vụ tỷ giá tiền tệ.", ex);
		}
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record ExchangeRateApiResponse(
			String result,
			@JsonProperty("base_code") String baseCode,
			@JsonProperty("time_last_update_utc") String timeLastUpdateUtc,
			Map<String, Double> rates
	) {
	}
}
