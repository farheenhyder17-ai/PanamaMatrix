
package com.panamamatrix.service;

import com.panamamatrix.engine.SimdBlackScholesEngine;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.util.Arrays;

import org.springframework.stereotype.Service;

@Service
public class OptionPricingService {

    private final SimdBlackScholesEngine engine =
            new SimdBlackScholesEngine();

    public OptionControllerResult priceCall(
            float spot,
            float strike,
            float volatility,
            float timeToMaturity,
            float riskFreeRate) {

        return calculate(
                new float[]{spot},
                new float[]{strike},
                new float[]{volatility},
                new float[]{timeToMaturity},
                riskFreeRate,
                false
        )[0];
    }

    public OptionControllerResult[] priceCalls(
            float[] spots,
            float[] strikes,
            float[] volatilities,
            float[] timesToMaturity,
            float riskFreeRate) {

        return calculate(
                spots, strikes, volatilities,
                timesToMaturity, riskFreeRate, false
        );
    }

    public OptionControllerResult pricePut(
            float spot,
            float strike,
            float volatility,
            float timeToMaturity,
            float riskFreeRate) {

        return calculate(
                new float[]{spot},
                new float[]{strike},
                new float[]{volatility},
                new float[]{timeToMaturity},
                riskFreeRate,
                true
        )[0];
    }

    public OptionControllerResult[] pricePuts(
            float[] spots,
            float[] strikes,
            float[] volatilities,
            float[] timesToMaturity,
            float riskFreeRate) {

        return calculate(
                spots, strikes, volatilities,
                timesToMaturity, riskFreeRate, true
        );
    }

    private OptionControllerResult[] calculate(
            float[] spots,
            float[] strikes,
            float[] volatilities,
            float[] timesToMaturity,
            float riskFreeRate,
            boolean put) {

        if (spots == null || strikes == null
                || volatilities == null || timesToMaturity == null) {
            throw new IllegalArgumentException(
                    "Input arrays cannot be null."
            );
        }

        int size = spots.length;

        if (size == 0 || strikes.length != size
                || volatilities.length != size
                || timesToMaturity.length != size) {
            throw new IllegalArgumentException(
                    "All input arrays must have the same non-zero length."
            );
        }

        float[] workingSpots = new float[size];
        float[] workingStrikes = new float[size];
        float[] workingVolatilities = new float[size];
        float[] workingTimes = new float[size];

        float[] prices = new float[size];
        float[] deltas = new float[size];
        float[] gammas = new float[size];

        try (Arena arena = Arena.ofConfined()) {

            MemorySegment offHeapSpots =
                    arena.allocate(ValueLayout.JAVA_FLOAT, size);

            MemorySegment offHeapStrikes =
                    arena.allocate(ValueLayout.JAVA_FLOAT, size);

            MemorySegment offHeapVolatilities =
                    arena.allocate(ValueLayout.JAVA_FLOAT, size);

            MemorySegment offHeapTimes =
                    arena.allocate(ValueLayout.JAVA_FLOAT, size);

            MemorySegment offHeapPrices =
                    arena.allocate(ValueLayout.JAVA_FLOAT, size);

            MemorySegment offHeapDeltas =
                    arena.allocate(ValueLayout.JAVA_FLOAT, size);

            MemorySegment offHeapGammas =
                    arena.allocate(ValueLayout.JAVA_FLOAT, size);

            // Store input data in off-heap memory.
            for (int i = 0; i < size; i++) {
                long offset = (long) i * Float.BYTES;

                offHeapSpots.set(
                        ValueLayout.JAVA_FLOAT, offset, spots[i]);

                offHeapStrikes.set(
                        ValueLayout.JAVA_FLOAT, offset, strikes[i]);

                offHeapVolatilities.set(
                        ValueLayout.JAVA_FLOAT, offset, volatilities[i]);

                offHeapTimes.set(
                        ValueLayout.JAVA_FLOAT, offset, timesToMaturity[i]);
            }

            // Copy off-heap inputs for the existing SIMD engine.
            for (int i = 0; i < size; i++) {
                long offset = (long) i * Float.BYTES;

                workingSpots[i] =
                        offHeapSpots.get(ValueLayout.JAVA_FLOAT, offset);

                workingStrikes[i] =
                        offHeapStrikes.get(ValueLayout.JAVA_FLOAT, offset);

                workingVolatilities[i] =
                        offHeapVolatilities.get(ValueLayout.JAVA_FLOAT, offset);

                workingTimes[i] =
                        offHeapTimes.get(ValueLayout.JAVA_FLOAT, offset);
            }

            // Perform option pricing.
            if (put) {
                engine.pricePuts(
                        workingSpots, workingStrikes,
                        workingVolatilities, workingTimes,
                        riskFreeRate, prices, deltas, gammas
                );
            } else {
                engine.priceCalls(
                        workingSpots, workingStrikes,
                        workingVolatilities, workingTimes,
                        riskFreeRate, prices, deltas, gammas
                );
            }

            // Store calculated results off-heap.
            for (int i = 0; i < size; i++) {
                long offset = (long) i * Float.BYTES;

                offHeapPrices.set(
                        ValueLayout.JAVA_FLOAT, offset, prices[i]);

                offHeapDeltas.set(
                        ValueLayout.JAVA_FLOAT, offset, deltas[i]);

                offHeapGammas.set(
                        ValueLayout.JAVA_FLOAT, offset, gammas[i]);
            }

            // Read results from off-heap memory.
            for (int i = 0; i < size; i++) {
                long offset = (long) i * Float.BYTES;

                prices[i] =
                        offHeapPrices.get(ValueLayout.JAVA_FLOAT, offset);

                deltas[i] =
                        offHeapDeltas.get(ValueLayout.JAVA_FLOAT, offset);

                gammas[i] =
                        offHeapGammas.get(ValueLayout.JAVA_FLOAT, offset);
            }
        }

        OptionControllerResult[] results =
                new OptionControllerResult[size];

        for (int i = 0; i < size; i++) {
            results[i] = new OptionControllerResult(
                    prices[i], deltas[i], gammas[i]
            );
        }

        return results;
    }

    public BenchmarkResult benchmark() {

        int size = 100_000;
        int warmupRuns = 5;
        int measurementRuns = 30;

        float[] spots = new float[size];
        float[] strikes = new float[size];
        float[] volatilities = new float[size];
        float[] times = new float[size];

        float[] simdPrices = new float[size];
        float[] simdDeltas = new float[size];
        float[] simdGammas = new float[size];

        float[] scalarPrices = new float[size];
        float[] scalarDeltas = new float[size];
        float[] scalarGammas = new float[size];

        for (int i = 0; i < size; i++) {
            spots[i] = 80.0f + (i % 50);
            strikes[i] = 90.0f + (i % 40);
            volatilities[i] = 0.15f + (i % 20) * 0.01f;
            times[i] = 0.5f + (i % 30) * 0.05f;
        }

        // Warmup runs.
        for (int i = 0; i < warmupRuns; i++) {
            engine.priceCalls(
                    spots, strikes, volatilities, times, 0.05f,
                    simdPrices, simdDeltas, simdGammas
            );

            engine.priceCallsScalar(
                    spots, strikes, volatilities, times, 0.05f,
                    scalarPrices, scalarDeltas, scalarGammas
            );
        }

        long[] simdTimes = new long[measurementRuns];
        long[] scalarTimes = new long[measurementRuns];

        // Measurement runs.
        for (int i = 0; i < measurementRuns; i++) {

            if (i % 2 == 0) {
                long start = System.nanoTime();

                engine.priceCalls(
                        spots, strikes, volatilities, times, 0.05f,
                        simdPrices, simdDeltas, simdGammas
                );

                simdTimes[i] = System.nanoTime() - start;

                start = System.nanoTime();

                engine.priceCallsScalar(
                        spots, strikes, volatilities, times, 0.05f,
                        scalarPrices, scalarDeltas, scalarGammas
                );

                scalarTimes[i] = System.nanoTime() - start;

            } else {
                long start = System.nanoTime();

                engine.priceCallsScalar(
                        spots, strikes, volatilities, times, 0.05f,
                        scalarPrices, scalarDeltas, scalarGammas
                );

                scalarTimes[i] = System.nanoTime() - start;

                start = System.nanoTime();

                engine.priceCalls(
                        spots, strikes, volatilities, times, 0.05f,
                        simdPrices, simdDeltas, simdGammas
                );

                simdTimes[i] = System.nanoTime() - start;
            }
        }

        double simdAverage = Arrays.stream(simdTimes)
                .average().orElse(0.0) / 1_000_000.0;

        double scalarAverage = Arrays.stream(scalarTimes)
                .average().orElse(0.0) / 1_000_000.0;

        double speedup = simdAverage > 0
                ? scalarAverage / simdAverage : 0;

        // Calculate throughput in options per second.
        double simdThroughput = simdAverage > 0
                ? size / (simdAverage / 1000.0) : 0;

        double scalarThroughput = scalarAverage > 0
                ? size / (scalarAverage / 1000.0) : 0;

        // Calculate SIMD performance improvement percentage.
        double performanceImprovementPercentage = speedup > 0
                ? (speedup - 1) * 100 : 0;

        return new BenchmarkResult(
                size, warmupRuns, measurementRuns,
                simdAverage, scalarAverage, speedup,
                simdThroughput, scalarThroughput,
                performanceImprovementPercentage
        );
    }

    public record BenchmarkResult(
            int optionsProcessed,
            int warmupRuns,
            int measurementRuns,
            double simdAverageMilliseconds,
            double scalarAverageMilliseconds,
            double speedup,
            double simdOptionsPerSecond,
            double scalarOptionsPerSecond,
            double performanceImprovementPercentage
    ) {}

    public record OptionControllerResult(
            float price,
            float delta,
            float gamma
    ) {}
}
