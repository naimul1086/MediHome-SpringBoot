# MediHome Backend (Spring Boot 3.4 / Java 21)

Layered REST & STOMP WebSocket backend migrated from the original Flask application (`naimul1086/MediHome`).

## Architecture

```
backend/src/main/java/com/medihome/
├── config/       # AppProperties, AdminBootstrapRunner
├── controller/   # REST controllers under /api/*
├── service/      # Transactional business logic
├── repository/   # Spring Data JPA repositories
├── entity/       # 14 PostgreSQL-mapped JPA entities
├── dto/          # Request/response Java records
├── mapper/       # Entity -> DTO mappers
├── security/     # JWT cookie/bearer filter, BCrypt, Spring Security config
├── exception/    # Global @RestControllerAdvice error handler
├── validation/   # File upload extension/type validation
├── websocket/    # STOMP /ws broker, channel auth interceptor, chat handler
├── email/        # Verification & order confirmation mail service
├── storage/      # Confined file storage for uploads & prescriptions
└── util/         # Number-to-words invoice formatter
```

## Running Locally

### With PostgreSQL
```bash
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/medihome
export SPRING_DATASOURCE_USERNAME=medihome
export SPRING_DATASOURCE_PASSWORD=your_db_password
export JWT_SECRET=your_32_plus_char_secret
mvn spring-boot:run
```

### Quick Local Dev (In-Memory H2 PostgreSQL Mode)
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

## Running Tests

```bash
mvn clean test
```
