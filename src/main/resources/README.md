# PanamaMatrix – Off-Heap Quantitative Pricing Engine

PanamaMatrix is a quantitative option pricing engine built using Java 27, Spring Boot, the Java Vector API, and the Foreign Function & Memory (FFM) API.

The project implements Black-Scholes option pricing for European call and put options, calculates option Greeks, and supports batch processing and performance benchmarking.

## Features

- **SIMD Processing:** Uses Java Vector API with `FloatVector.SPECIES_256` to process multiple floating-point values in parallel.
- **Black-Scholes Pricing:** Calculates European call and put option prices.
- **Option Greeks:** Computes Delta and Gamma.
- **Batch Processing:** Supports pricing multiple options in a single request.
- **Off-Heap Memory:** Uses Java FFM API with `Arena` and `MemorySegment` for native memory allocation and storage.
- **Benchmarking:** Compares SIMD and scalar pricing performance.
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

Ensure Java 27 is installed.

Run the application using:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.jvmArguments=--add-modules=jdk.incubator.vector"
```

The application runs on:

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

Test configuration: 100,000 options, 5 warmup runs, and 10 measurement runs.

| Metric | Result |
|---|---:|
| SIMD Average | 138.88 ms |
| Scalar Average | 25.65 ms |
| SIMD/Scalar Speedup | 0.185x |

The benchmark shows that the scalar implementation was faster on the tested hardware. SIMD performance depends on workload, implementation, JVM optimization, and processor architecture.

## Off-Heap Memory Implementation

The service uses the Java Foreign Function & Memory API to allocate native memory through `Arena` and `MemorySegment`.

The current implementation transfers data between native memory segments and Java arrays before invoking the existing SIMD engine. Therefore, it demonstrates FFM-based off-heap storage, but does not perform zero-copy SIMD calculations directly on native memory.

## Build and Test

Run:

```powershell
.\mvnw.cmd clean test
```

## Project Goal

The goal of PanamaMatrix is to explore modern Java capabilities for quantitative finance, including SIMD computation, native memory management, option pricing, and portfolio-scale processing.