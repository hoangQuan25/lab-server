package com.lab.demo.transit;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.lab.demo.exception.ExternalServiceException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Component
public class HttpTransitGateway implements TransitGateway {

	private static final ParameterizedTypeReference<List<OdptTrainInfoRaw>> RESPONSE_TYPE =
			new ParameterizedTypeReference<>() {
			};

	private final RestClient restClient;

	public HttpTransitGateway(TransitProperties properties) {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(properties.getConnectTimeoutMs());
		requestFactory.setReadTimeout(properties.getReadTimeoutMs());

		this.restClient = RestClient.builder()
				.baseUrl(Objects.requireNonNull(properties.getBaseUrl()))
				.requestFactory(requestFactory)
				.build();
	}

	@Override
	public List<OdptTrainInfo> fetchTrainInformation(String operatorId, String apiKey) {
		try {
			List<OdptTrainInfoRaw> rawList = restClient.get()
					.uri(uriBuilder -> uriBuilder
							.path("/api/v4/odpt:TrainInformation")
							.queryParam("odpt:operator", operatorId)
							.queryParam("acl:consumerKey", apiKey)
							.build())
					.retrieve()
					.body(Objects.requireNonNull(RESPONSE_TYPE));

			if (rawList == null) {
				return Collections.emptyList();
			}

			return rawList.stream()
					.map(item -> new OdptTrainInfo(
							item.railway(),
							item.operator(),
							extractLang(item.trainInformationStatus(), "ja"),
							extractLang(item.trainInformationStatus(), "en"),
							extractLang(item.trainInformationText(), "ja"),
							extractLang(item.trainInformationText(), "en"),
							item.date()
					))
					.toList();
		} catch (Exception ex) {
			log.warn("Failed to fetch ODPT train information for operator={}: {}", operatorId, ex.getMessage());
			throw new ExternalServiceException("Không thể kết nối dữ liệu tàu điện ODPT.", ex);
		}
	}

	private String extractLang(Map<String, String> map, String lang) {
		if (map == null) {
			return null;
		}
		return map.get(lang);
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OdptTrainInfoRaw(
			@JsonProperty("odpt:railway") String railway,
			@JsonProperty("odpt:operator") String operator,
			@JsonProperty("odpt:trainInformationStatus") Map<String, String> trainInformationStatus,
			@JsonProperty("odpt:trainInformationText") Map<String, String> trainInformationText,
			@JsonProperty("dc:date") String date
	) {
	}
}
