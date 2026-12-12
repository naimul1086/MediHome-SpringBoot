# MediHome — Java Spring Boot + Independent HTML/CSS/JS Platform

Spring Boot 3.4 (Java 21) + PostgreSQL + Flyway + Spring Security + STOMP WebSocket platform with an independent bilingual (English / বাংলা) Liquid Glass HTML5/CSS3/Vanilla JS frontend served directly by Spring Boot (no Node.js required locally).

## Run Locally in IntelliJ IDEA (No Node.js Required)

1. **Unzip & Open** the project folder (or `backend/pom.xml`) in **IntelliJ IDEA** with **JDK 21**.
2. **Database Setup (PostgreSQL):**
   - Create an empty PostgreSQL database named `medihome` (e.g. `CREATE DATABASE medihome;`).
   - Copy `.env.example` to `.env` in the project root and enter your PostgreSQL password, Gmail SMTP credentials (if `MAIL_ENABLED=true`), and optional admin credentials. Spring Boot reads `.env` automatically on startup.
   - *(Or skip PostgreSQL completely by choosing the **MediHome (Quick Dev - H2)** run configuration.)*
3. **Press Run** on **MediHome (PostgreSQL + .env)** (or **MediHome (Quick Dev - H2)**) in IntelliJ IDEA.
4. **Open in Browser:**
   - **On your laptop:** `http://localhost:8080`
   - **On your phone (same Wi-Fi):** check the `Phone / Same Wi-Fi Network: http://<your-ip>:8080` URL printed in IntelliJ's Run console. *(On Windows, allow Java / port `8080` through Windows Defender Firewall if prompted.)*

## Run Backend Tests
```bash
mvn -f backend/pom.xml clean test
```

## Docker Compose (Optional)
```bash
cp .env.example .env
docker compose up --build
```
