# PanamaMatrix – Off-Heap Quantitative Pricing Engine

PanamaMatrix is a quantitative option pricing engine built using Java 27, Spring Boot, the Java Vector API, and the Foreign Function & Memory (FFM) API.

The project implements Black-Scholes pricing for European call and put options, calculates option Greeks, supports batch processing, and provides performance benchmarking between SIMD and scalar implementations.

## Features

- **SIMD Processing:** Uses Java Vector API with `FloatVector.SPECIES_256` to process multiple floating-point values in parallel.
- **Black-Scholes Pricing:** Calculates European call and put option prices.
- **Option Greeks:** Computes Delta and Gamma.
- **Batch Processing:** Supports pricing multiple options in a single request.
- **Off-Heap Memory:** Uses Java FFM API with `Arena` and `MemorySegment` for native memory allocation and storage.
- **Performance Benchmarking:** Compares SIMD and scalar pricing execution times.
- **Performance Metrics:** Reports execution time, speedup, throughput, and percentage performance improvement.
- **Input Validation:** Handles invalid input with appropriate HTTP error responses.

## Technologies Used

- Java 27
- Spring Boot 4.2.1
- Java Vector API
- Java Foreign Function & Memory API
- Maven
- REST API
- Postman

## Project Structure

```text
src/
├── main/
│   ├── java/com/panamamatrix/
│   │   ├── controller/
│   │   ├── engine/
│   │   ├── service/
│   │   └── PanamamatrixApplication.java
│   └── resources/
│       └── application.properties
└── test/
```

## Running the Application

Ensure Java 27 is installed and configured.

Run the application from the project root using:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.jvmArguments=--add-modules=jdk.incubator.vector" "-Dspring-boot.run.optimizedLaunch=false"
```

The application runs at:

`http://localhost:8081`

## API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/options/price` | Price a single call option |
| POST | `/api/options/price/batch` | Price multiple call options |
| POST | `/api/options/put` | Price a single put option |
| POST | `/api/options/put/batch` | Price multiple put options |
| POST | `/api/options/benchmark` | Compare SIMD and scalar performance |

## Sample Request

```json
{
  "spot": 100,
  "strike": 100,
  "volatility": 0.2,
  "timeToMaturity": 1,
  "riskFreeRate": 0.05
}
```

## Benchmark Results

The benchmark compares the SIMD and scalar implementations using 100,000 options, 5 warmup runs, and 30 measurement runs.

One recorded benchmark result:

| Metric | Result |
|---|---:|
| Options Processed | 100,000 |
| Warmup Runs | 5 |
| Measurement Runs | 30 |
| SIMD Average Time | 2.02484 ms |
| Scalar Average Time | 4.53497 ms |
| SIMD/Scalar Speedup | 2.24x |
| SIMD Throughput | 49,386,618 options/sec |
| Scalar Throughput | 22,050,863 options/sec |
| Performance Improvement | 123.97% |

The measured result shows that the SIMD implementation was approximately 2.24 times faster than the scalar implementation in this run.

Performance can vary depending on processor architecture, JVM compilation, system workload, and runtime conditions. These figures represent one benchmark run and are not guaranteed performance values.

## Off-Heap Memory Implementation

The service uses the Java Foreign Function & Memory API to allocate native memory through `Arena` and `MemorySegment`.

The current implementation transfers data between native memory segments and Java arrays before invoking the SIMD engine. Therefore, it demonstrates FFM-based off-heap storage but does not perform zero-copy SIMD calculations directly on native memory.

## Build and Test

Run the following command:

```powershell
.\mvnw.cmd clean test
```

## Project Goal

The goal of PanamaMatrix is to explore modern Java capabilities for quantitative finance, including SIMD computation, native memory management, Black-Scholes option pricing, and portfolio-scale processing.