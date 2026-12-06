package com.lab.demo.currency;

import com.lab.demo.currency.dto.CurrencyRateResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/currency")
@RequiredArgsConstructor
public class CurrencyController {

	private final CurrencyService currencyService;

	@GetMapping("/rate")
	public ResponseEntity<CurrencyRateResponse> getRate(
			@RequestParam(defaultValue = "JPY") String from,
			@RequestParam(defaultValue = "VND") String to,
			@RequestParam(defaultValue = "false") boolean refresh
	) {
		return ResponseEntity.ok(currencyService.getExchangeRate(from, to, refresh));
	}
}
