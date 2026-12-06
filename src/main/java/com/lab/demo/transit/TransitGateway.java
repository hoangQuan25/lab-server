package com.lab.demo.transit;

import java.util.List;

public interface TransitGateway {

	List<OdptTrainInfo> fetchTrainInformation(String operatorId, String apiKey);

	record OdptTrainInfo(
			String railwayId,
			String operatorId,
			String statusJa,
			String statusEn,
			String textJa,
			String textEn,
			String updatedAt
	) {
	}
}
