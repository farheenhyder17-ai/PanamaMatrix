
package com.panamamatrix.controller;

import com.panamamatrix.service.OptionPricingService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/options")
public class OptionController {

    private final OptionPricingService pricingService;

    public OptionController(OptionPricingService pricingService) {
        this.pricingService = pricingService;
    }

    @PostMapping("/price")
    public OptionResponse calculatePrice(
            @Valid @RequestBody OptionRequest request) {

        var result = pricingService.priceCall(
                request.spot(), request.strike(),
                request.volatility(), request.timeToMaturity(),
                request.riskFreeRate()
        );

        return new OptionResponse(
                result.price(), result.delta(), result.gamma()
        );
    }

    @PostMapping("/price/batch")
    public OptionResponse[] calculateBatchPrices(
            @Valid @RequestBody BatchOptionRequest request) {

        return convert(
                pricingService.priceCalls(
                        request.spots(), request.strikes(),
                        request.volatilities(), request.timesToMaturity(),
                        request.riskFreeRate()
                )
        );
    }

    @PostMapping("/put")
    public OptionResponse calculatePut(
            @Valid @RequestBody OptionRequest request) {

        var result = pricingService.pricePut(
                request.spot(), request.strike(),
                request.volatility(), request.timeToMaturity(),
                request.riskFreeRate()
        );

        return new OptionResponse(
                result.price(), result.delta(), result.gamma()
        );
    }

    @PostMapping("/put/batch")
    public OptionResponse[] calculateBatchPuts(
            @Valid @RequestBody BatchOptionRequest request) {

        return convert(
                pricingService.pricePuts(
                        request.spots(), request.strikes(),
                        request.volatilities(), request.timesToMaturity(),
                        request.riskFreeRate()
                )
        );
    }

    private OptionResponse[] convert(
            OptionPricingService.OptionControllerResult[] results) {

        OptionResponse[] responses = new OptionResponse[results.length];

        for (int i = 0; i < results.length; i++) {
            responses[i] = new OptionResponse(
                    results[i].price(),
                    results[i].delta(),
                    results[i].gamma()
            );
        }

        return responses;
    }

    public record OptionRequest(
            @NotNull
            @DecimalMin(value = "0.0", inclusive = false)
            Float spot,

            @NotNull
            @DecimalMin(value = "0.0", inclusive = false)
            Float strike,

            @NotNull
            @DecimalMin(value = "0.0", inclusive = false)
            Float volatility,

            @NotNull
            @DecimalMin(value = "0.0", inclusive = false)
            Float timeToMaturity,

            @NotNull
            Float riskFreeRate
    ) {}

    public record BatchOptionRequest(
            @NotNull @Size(min = 1)
            float[] spots,

            @NotNull @Size(min = 1)
            float[] strikes,

            @NotNull @Size(min = 1)
            float[] volatilities,

            @NotNull @Size(min = 1)
            float[] timesToMaturity,

            @NotNull
            Float riskFreeRate
    ) {}

    @PostMapping("/benchmark")
    public OptionPricingService.BenchmarkResult benchmark() {
        return pricingService.benchmark();
    }

    public record OptionResponse(
            float price,
            float delta,
            float gamma
    ) {}

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleInvalidInput(
            IllegalArgumentException exception) {

        return ResponseEntity
                .badRequest()
                .body(exception.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<String> handleValidationErrors(
            MethodArgumentNotValidException exception) {

        String message = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .findFirst()
                .orElse("Invalid request. Please check the supplied values.");

        return ResponseEntity
                .badRequest()
                .body(message);
    }
}
