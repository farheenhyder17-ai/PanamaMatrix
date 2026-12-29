
package com.panamamatrix.engine;

import jdk.incubator.vector.FloatVector;
import jdk.incubator.vector.VectorOperators;
import jdk.incubator.vector.VectorSpecies;

public class SimdBlackScholesEngine {

    private static final VectorSpecies<Float> SPECIES =
            FloatVector.SPECIES_256;

    private static final float HALF = 0.5f;
    private static final float INV_SQRT_2PI = 0.3989422804f;

    private static final float P = 0.2316419f;
    private static final float B1 = 0.319381530f;
    private static final float B2 = -0.356563782f;
    private static final float B3 = 1.781477937f;
    private static final float B4 = -1.821255978f;
    private static final float B5 = 1.330274429f;

    public void priceCalls(
            float[] spot,
            float[] strike,
            float[] volatility,
            float[] timeToMaturity,
            float riskFreeRate,
            float[] prices,
            float[] deltas,
            float[] gammas) {

        validateInputs(
                spot, strike, volatility, timeToMaturity,
                riskFreeRate, prices, deltas, gammas
        );

        int length = spot.length;
        int upperBound = SPECIES.loopBound(length);

        FloatVector one = FloatVector.broadcast(SPECIES, 1.0f);
        FloatVector rate = FloatVector.broadcast(SPECIES, riskFreeRate);
        FloatVector half = FloatVector.broadcast(SPECIES, HALF);
        FloatVector invSqrt2Pi =
                FloatVector.broadcast(SPECIES, INV_SQRT_2PI);

        FloatVector p = FloatVector.broadcast(SPECIES, P);
        FloatVector b1 = FloatVector.broadcast(SPECIES, B1);
        FloatVector b2 = FloatVector.broadcast(SPECIES, B2);
        FloatVector b3 = FloatVector.broadcast(SPECIES, B3);
        FloatVector b4 = FloatVector.broadcast(SPECIES, B4);
        FloatVector b5 = FloatVector.broadcast(SPECIES, B5);

        for (int i = 0; i < upperBound; i += SPECIES.length()) {

            FloatVector s = FloatVector.fromArray(SPECIES, spot, i);
            FloatVector k = FloatVector.fromArray(SPECIES, strike, i);
            FloatVector v = FloatVector.fromArray(SPECIES, volatility, i);
            FloatVector t = FloatVector.fromArray(SPECIES, timeToMaturity, i);

            FloatVector sqrtT = t.lanewise(VectorOperators.SQRT);
            FloatVector sigmaRootT = v.mul(sqrtT);

            FloatVector logRatio =
                    s.div(k).lanewise(VectorOperators.LOG);

            FloatVector numerator = logRatio.add(
                    rate.add(half.mul(v.mul(v))).mul(t)
            );

            FloatVector d1 = numerator.div(sigmaRootT);
            FloatVector d2 = d1.sub(sigmaRootT);

            FloatVector discountFactor =
                    rate.neg().mul(t).lanewise(VectorOperators.EXP);

            // Calculate each PDF once and reuse it in the CDF.
            FloatVector pdfD1 = normalPdf(d1, invSqrt2Pi);
            FloatVector pdfD2 = normalPdf(d2, invSqrt2Pi);

            FloatVector nd1 = normalCdf(
                    d1, pdfD1, one, p, b1, b2, b3, b4, b5
            );

            FloatVector nd2 = normalCdf(
                    d2, pdfD2, one, p, b1, b2, b3, b4, b5
            );

            FloatVector price =
                    s.mul(nd1).sub(k.mul(discountFactor).mul(nd2));

            FloatVector delta = nd1;

            FloatVector gamma =
                    pdfD1.div(s.mul(sigmaRootT));

            price.intoArray(prices, i);
            delta.intoArray(deltas, i);
            gamma.intoArray(gammas, i);
        }

        // Handle elements that do not fill a complete vector.
        for (int i = upperBound; i < length; i++) {

            float s = spot[i];
            float k = strike[i];
            float v = volatility[i];
            float t = timeToMaturity[i];

            float sqrtT = (float) Math.sqrt(t);
            float sigmaRootT = v * sqrtT;

            float d1 = (
                    (float) Math.log(s / k)
                    + (riskFreeRate + HALF * v * v) * t
            ) / sigmaRootT;

            float d2 = d1 - sigmaRootT;
            float discount = (float) Math.exp(-riskFreeRate * t);

            float pdfD1 = normalPdfScalar(d1);
            float nd1 = normalCdfScalar(d1, pdfD1);
            float nd2 = normalCdfScalar(
                    d2, normalPdfScalar(d2)
            );

            prices[i] = s * nd1 - k * discount * nd2;
            deltas[i] = nd1;
            gammas[i] = pdfD1 / (s * sigmaRootT);
        }
    }

    // Scalar implementation for performance comparison.
    public void priceCallsScalar(
            float[] spot,
            float[] strike,
            float[] volatility,
            float[] timeToMaturity,
            float riskFreeRate,
            float[] prices,
            float[] deltas,
            float[] gammas) {

        validateInputs(
                spot, strike, volatility, timeToMaturity,
                riskFreeRate, prices, deltas, gammas
        );

        for (int i = 0; i < spot.length; i++) {

            float s = spot[i];
            float k = strike[i];
            float v = volatility[i];
            float t = timeToMaturity[i];

            float sqrtT = (float) Math.sqrt(t);
            float sigmaRootT = v * sqrtT;

            float d1 = (
                    (float) Math.log(s / k)
                    + (riskFreeRate + HALF * v * v) * t
            ) / sigmaRootT;

            float d2 = d1 - sigmaRootT;
            float discount = (float) Math.exp(-riskFreeRate * t);

            float pdfD1 = normalPdfScalar(d1);

            float nd1 = normalCdfScalar(d1, pdfD1);
            float nd2 = normalCdfScalar(
                    d2, normalPdfScalar(d2)
            );

            prices[i] = s * nd1 - k * discount * nd2;
            deltas[i] = nd1;
            gammas[i] = pdfD1 / (s * sigmaRootT);
        }
    }

    public void pricePuts(
            float[] spot,
            float[] strike,
            float[] volatility,
            float[] timeToMaturity,
            float riskFreeRate,
            float[] prices,
            float[] deltas,
            float[] gammas) {

        priceCalls(
                spot, strike, volatility, timeToMaturity,
                riskFreeRate, prices, deltas, gammas
        );

        for (int i = 0; i < spot.length; i++) {

            float discountFactor = (float) Math.exp(
                    -riskFreeRate * timeToMaturity[i]
            );

            prices[i] = prices[i] - spot[i]
                    + strike[i] * discountFactor;

            deltas[i] = deltas[i] - 1.0f;
        }
    }

    private FloatVector normalCdf(
            FloatVector x,
            FloatVector pdf,
            FloatVector one,
            FloatVector p,
            FloatVector b1,
            FloatVector b2,
            FloatVector b3,
            FloatVector b4,
            FloatVector b5) {

        FloatVector absX = x.abs();

        FloatVector t = one.div(
                one.add(p.mul(absX))
        );

        // Horner's method.
        FloatVector polynomial = b5.mul(t).add(b4);
        polynomial = polynomial.mul(t).add(b3);
        polynomial = polynomial.mul(t).add(b2);
        polynomial = polynomial.mul(t).add(b1);
        polynomial = polynomial.mul(t);

        FloatVector positiveCdf = one.sub(pdf.mul(polynomial));

        return positiveCdf.blend(
                one.sub(positiveCdf),
                x.lt(0.0f)
        );
    }

    private FloatVector normalPdf(
            FloatVector x,
            FloatVector invSqrt2Pi) {

        return x.mul(x)
                .mul(-HALF)
                .lanewise(VectorOperators.EXP)
                .mul(invSqrt2Pi);
    }

    private float normalPdfScalar(float x) {

        return (float) Math.exp(-HALF * x * x)
                * INV_SQRT_2PI;
    }

    private float normalCdfScalar(float x, float pdf) {

        float absX = Math.abs(x);
        float t = 1.0f / (1.0f + P * absX);

        // Horner's method.
        float polynomial = B5;
        polynomial = polynomial * t + B4;
        polynomial = polynomial * t + B3;
        polynomial = polynomial * t + B2;
        polynomial = polynomial * t + B1;
        polynomial = polynomial * t;

        float positiveCdf = 1.0f - pdf * polynomial;

        return x < 0.0f
                ? 1.0f - positiveCdf
                : positiveCdf;
    }

    private void validateInputs(
            float[] spot,
            float[] strike,
            float[] volatility,
            float[] timeToMaturity,
            float riskFreeRate,
            float[] prices,
            float[] deltas,
            float[] gammas) {

        checkArray(spot, "spot");
        checkArray(strike, "strike");
        checkArray(volatility, "volatility");
        checkArray(timeToMaturity, "timeToMaturity");
        checkArray(prices, "prices");
        checkArray(deltas, "deltas");
        checkArray(gammas, "gammas");

        int length = spot.length;

        if (strike.length != length
                || volatility.length != length
                || timeToMaturity.length != length
                || prices.length != length
                || deltas.length != length
                || gammas.length != length) {

            throw new IllegalArgumentException(
                    "All input and output arrays must have the same length."
            );
        }

        if (!Float.isFinite(riskFreeRate)) {
            throw new IllegalArgumentException(
                    "Risk-free rate must be finite."
            );
        }

        for (int i = 0; i < length; i++) {

            if (!Float.isFinite(spot[i]) || spot[i] <= 0.0f) {
                throw new IllegalArgumentException(
                        "Spot price must be positive and finite at index " + i
                );
            }

            if (!Float.isFinite(strike[i]) || strike[i] <= 0.0f) {
                throw new IllegalArgumentException(
                        "Strike price must be positive and finite at index " + i
                );
            }

            if (!Float.isFinite(volatility[i]) || volatility[i] <= 0.0f) {
                throw new IllegalArgumentException(
                        "Volatility must be positive and finite at index " + i
                );
            }

            if (!Float.isFinite(timeToMaturity[i])
                    || timeToMaturity[i] <= 0.0f) {

                throw new IllegalArgumentException(
                        "Time to maturity must be positive and finite at index " + i
                );
            }
        }
    }

    private void checkArray(float[] array, String name) {

        if (array == null) {
            throw new IllegalArgumentException(
                    name + " array cannot be null."
            );
        }
    }
}
