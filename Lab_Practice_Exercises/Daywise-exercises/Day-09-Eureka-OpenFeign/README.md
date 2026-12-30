# Day 09: Eureka and OpenFeign

## Purpose

Demonstrates Eureka service discovery and OpenFeign client communication.

## Modules

- Eureka server: 8761
- Student service: 8081
- Course service: 8082
- Marks service: 8083

## Run

Start Eureka first, then start each remaining module in a separate terminal:

```powershell
cd src\eureka-server
mvn spring-boot:run
```

Configure `DB_USERNAME` and `DB_PASSWORD`, and create the required MySQL databases.
