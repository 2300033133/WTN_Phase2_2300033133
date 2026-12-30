# Day 12: Kafka

## Purpose

Demonstrates Kafka producer and consumer configuration in Eureka-based student and marks services.

## Modules

- Eureka server: 8761
- Student service: 8081
- Marks service: 8083

The Kafka bootstrap address defaults to `localhost:19092`.

## Run

Start Kafka, MySQL, Eureka, and the two domain services. Run each Maven module in a separate terminal:

```powershell
mvn spring-boot:run
```

Set `KAFKA_BOOTSTRAP_SERVERS` if the broker address differs from the default. Set `DB_USERNAME` and `DB_PASSWORD` for MySQL.
