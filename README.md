# Grid07 — API Gateway & Guardrail Engine

Spring Boot microservice with Redis-backed virality engine, atomic guardrails, and smart batching notifications.

---

## Table of Contents
1. [Tech Stack](#tech-stack)
2. [Prerequisites — Install Everything](#prerequisites)
3. [Project Setup — Step by Step](#project-setup)
4. [Running with Docker](#running-with-docker)
5. [Configuration Reference](#configuration-reference)
6. [API Reference & curl Examples](#api-reference)
7. [Testing](#testing)
8. [Thread-Safety Explanation](#thread-safety)
9. [Architecture & Design Decisions](#architecture)
10. [Postman Collection](#postman)

---

## Tech Stack

| Component       | Technology               |
|----------------|--------------------------|
| Language        | Java 17                  |
| Framework       | Spring Boot 3.2.5        |
| Database        | PostgreSQL 16            |
| Cache / Locks   | Redis 7                  |
| ORM             | Spring Data JPA (Hibernate) |
| Build Tool      | Maven 3.9+               |
| Docs            | SpringDoc OpenAPI 3 (Swagger UI) |
| Containerisation| Docker + Docker Compose  |

---

## Prerequisites

Install every tool below before starting.

### 1. Java 17

```bash
# macOS
brew install openjdk@17
echo 'export JAVA_HOME=$(brew --prefix openjdk@17)' >> ~/.zshrc
source ~/.zshrc

# Ubuntu / Debian
sudo apt update
sudo apt install -y openjdk-17-jdk
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64

# Verify
java -version
# Expected: openjdk version "17.x.x"
```

### 2. Maven 3.9+

```bash
# macOS
brew install maven

# Ubuntu
sudo apt install -y maven

# Verify
mvn -version
# Expected: Apache Maven 3.9.x
```

### 3. Docker & Docker Compose

```bash
# macOS — install Docker Desktop from https://www.docker.com/products/docker-desktop/

# Ubuntu
sudo apt update
sudo apt install -y docker.io docker-compose-plugin
sudo usermod -aG docker $USER
newgrp docker

# Verify
docker --version          # Docker version 24.x.x
docker compose version    # Docker Compose version v2.x.x
```

### 4. (Optional) Redis CLI — for manual inspection

```bash
# macOS
brew install redis

# Ubuntu
sudo apt install -y redis-tools

# Verify
redis-cli --version
```

---

## Project Setup

Follow these steps **in order**.

### Step 1 — Clone / Download the Project

```bash
git clone https://github.com/your-username/grid07-assignment.git
cd grid07-assignment
```

### Step 2 — Start PostgreSQL and Redis with Docker Compose

```bash
# From the project root (where docker-compose.yml lives)
docker compose up -d

# Verify both containers are healthy
docker compose ps
```

Expected output:
```
NAME                STATUS
grid07-postgres     running (healthy)
grid07-redis        running (healthy)
```

### Step 3 — Verify Connections

```bash
# Test PostgreSQL
docker exec -it grid07-postgres psql -U grid07user -d grid07db -c "SELECT 1;"
# Expected: " ?column? \n----------\n        1 "

# Test Redis
docker exec -it grid07-redis redis-cli PING
# Expected: PONG
```

### Step 4 — Build the Project

```bash
mvn clean install -DskipTests
# Expected: BUILD SUCCESS
```

### Step 5 — Run the Application

```bash
mvn spring-boot:run
```

Or run the JAR directly:
```bash
java -jar target/grid07-assignment-1.0.0.jar
```

Expected console output:
```
Started Grid07Application in 3.x seconds (JVM running for 4.x)
```

### Step 6 — Open Swagger UI

```
http://localhost:8080/swagger-ui.html
```

All endpoints are documented and testable from the browser.

---

## Running with Docker

You can also run the Spring Boot app itself in Docker (optional).

```bash
# Build the image
docker build -t grid07-app .

# Run everything together
docker compose --profile app up -d
```

---

## Configuration Reference

All config lives in `src/main/resources/application.yml`.

### PostgreSQL Settings

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/grid07db
    username: grid07user
    password: grid07pass
```

To change: update the values here AND in `docker-compose.yml` under the `postgres` service environment block. They must match.

### Redis Settings

```yaml
spring:
  data:
    redis:
      host: localhost
      port: 6379
```

No password is set by default. To add one:
1. Add `password: yourpassword` under the `redis` block in `application.yml`
2. Add `command: redis-server --requirepass yourpassword` in `docker-compose.yml`

### Guardrail Settings

```yaml
app:
  redis:
    bot-count-max: 100               # max bot replies per post
    bot-cooldown-ttl-minutes: 10     # bot↔human cooldown window
    notification-cooldown-ttl-minutes: 15  # notification batching window
    comment-max-depth: 20            # max nested depth
  scheduler:
    notification-sweep-cron: "0 */5 * * * *"  # sweeper runs every 5 min
```

Change any of these values and restart — no code changes needed.

---

## API Reference

### Base URL
```
http://localhost:8080
```

### Create a User

```bash
curl -X POST http://localhost:8080/api/users \
  -H "Content-Type: application/json" \
  -d '{"username": "alice", "isPremium": false}'
```

Response:
```json
{
  "success": true,
  "message": "User created.",
  "data": { "id": 1, "username": "alice", "isPremium": false }
}
```

### Create a Bot

```bash
curl -X POST http://localhost:8080/api/bots \
  -H "Content-Type: application/json" \
  -d '{"name": "GPT-Replica", "personaDescription": "Helpful assistant"}'
```

### Create a Post (by user)

```bash
curl -X POST http://localhost:8080/api/posts \
  -H "Content-Type: application/json" \
  -d '{"authorId": 1, "authorType": "USER", "content": "Hello Grid07!"}'
```

### Add a Human Comment

```bash
curl -X POST http://localhost:8080/api/posts/1/comments \
  -H "Content-Type: application/json" \
  -d '{
    "authorId": 1,
    "authorType": "USER",
    "content": "Nice post!",
    "parentCommentId": null,
    "targetUserId": null
  }'
```

### Add a Bot Comment (triggers guardrails)

```bash
curl -X POST http://localhost:8080/api/posts/1/comments \
  -H "Content-Type: application/json" \
  -d '{
    "authorId": 1,
    "authorType": "BOT",
    "content": "Bot says hello!",
    "parentCommentId": null,
    "targetUserId": 1
  }'
```

**429 response when horizontal cap exceeded:**
```json
{
  "success": false,
  "error": "Post 1 has reached the maximum of 100 bot replies."
}
```

**429 response when cooldown active:**
```json
{
  "success": false,
  "error": "Bot 1 is in cooldown for user 1. Try again in 10 minutes."
}
```

**422 response when depth exceeded:**
```json
{
  "success": false,
  "error": "Comment depth 21 exceeds maximum depth of 20."
}
```

### Like a Post

```bash
curl -X POST http://localhost:8080/api/posts/1/like \
  -H "Content-Type: application/json" \
  -d '{"userId": 1}'
```

### Get All Posts (includes virality score)

```bash
curl http://localhost:8080/api/posts
```

### Get Comments for a Post

```bash
curl http://localhost:8080/api/posts/1/comments
```

---

## Testing

### Run All Tests

```bash
mvn test
```

### Run Only Unit Tests

```bash
mvn test -Dgroups="unit"
```

### Run the Concurrency Test (requires running Postgres + Redis)

```bash
mvn test -Dtest=ConcurrencyTest -Dspring.profiles.active=test
```

Expected output:
```
=== Concurrency Test Results ===
Accepted : 100
Rejected : 100
DB count : 100
BUILD SUCCESS
```

### Inspect Redis Keys Manually

```bash
# Connect to Redis inside Docker
docker exec -it grid07-redis redis-cli

# Check bot comment count for post 1
GET post:1:bot_count

# Check virality score for post 1
GET post:1:virality_score

# Check cooldown key
EXISTS cooldown:bot_1:human_1

# List all pending notification keys
KEYS user:*:pending_notifs

# View pending notifications for user 1
LRANGE user:1:pending_notifs 0 -1

# Check all keys
KEYS *
```

---

## Thread-Safety Explanation

### The Problem
With 200 concurrent requests hitting `POST /api/posts/1/comments`, a naive implementation using `GET + compare + INCR` would have a race condition. Two threads could both read `bot_count = 99`, both increment to `100`, and both succeed — leaving `101` comments in the database.

### The Solution — Lua Script

The horizontal cap uses a Lua script registered as a `DefaultRedisScript` bean:

```lua
local current = redis.call('INCR', KEYS[1])
if current > tonumber(ARGV[1]) then
    redis.call('DECR', KEYS[1])
    return -1
end
return current
```

**Why this is atomic:**
- Redis executes Lua scripts as a single indivisible unit using its single-threaded event loop.
- No other Redis command can execute between the `INCR` and the comparison.
- If the incremented value exceeds 100, it is immediately decremented back, and `-1` is returned.
- The caller receives `-1` and throws HTTP 429. The counter never stays above 100.
- Even with 10,000 concurrent threads, the database will store **exactly 100** bot comments.

### Cooldown Cap — SET NX

```java
redisTemplate.opsForValue().setIfAbsent(key, "1", Duration.ofMinutes(10));
```

`SET key value NX EX seconds` is a single atomic Redis command. Only one caller out of any number of concurrent callers will receive `true`. All others see the key already exists and are blocked.

### Statelessness
- No `HashMap`, `ConcurrentHashMap`, or `static` variables are used anywhere.
- All counters, cooldowns, and notification queues live exclusively in Redis.
- Any number of application instances can run behind a load balancer — all share the same Redis state.

---

## Architecture & Design Decisions

### Clean Layered Architecture
```
Controller → Service → Repository (PostgreSQL)
                 ↘ GuardrailService → Redis
                 ↘ ViralityService  → Redis
                 ↘ NotificationService → Redis
```

### Redis as Gatekeeper, PostgreSQL as Source of Truth
Redis guardrails are checked **before** any DB write. If a guardrail fails (429/422), the DB transaction never starts. If the DB write fails after Redis is updated (e.g. network error), the Lua script's bot_count is already decremented — Redis stays consistent.

### @Transactional Placement
`@Transactional` is applied at the service layer, never the controller. This is a Spring best practice — it gives the service full control over transaction boundaries.

### Java Records for DTOs
All Request/Response DTOs use Java 17 `record` types — immutable, concise, and automatically generate `equals`, `hashCode`, and `toString`.

### Scheduler
`NotificationSweeper` uses Spring's `@Scheduled` with a cron expression from `application.yml`. The cron runs every 5 minutes. Redis `KEYS` scans for `user:*:pending_notifs` pattern, then atomically pops + deletes each list.

### Database Indexes
Defined directly on entities via `@Index` annotations. Key indexes:
- `posts(author_id)` — fast lookup by author
- `comments(post_id)` — fast fetch of all comments per post
- `comments(parent_comment_id)` — fast fetch of thread replies
- `post_likes(post_id, user_id)` — unique constraint + fast duplicate check

---

## Postman Collection

Import `Grid07_Postman_Collection.json` into Postman:

1. Open Postman
2. Click **Import** (top-left)
3. Select `Grid07_Postman_Collection.json`
4. Set the `baseUrl` variable to `http://localhost:8080`
5. Set `userId`, `botId`, `postId` after creating resources

---

## Quick Start (TL;DR)

```bash
# 1. Start infrastructure
docker compose up -d

# 2. Build
mvn clean install -DskipTests

# 3. Run
mvn spring-boot:run

# 4. Open Swagger
open http://localhost:8080/swagger-ui.html

# 5. Run tests
mvn test
```

---

## Troubleshooting

| Problem | Fix |
|---------|-----|
| `Connection refused` on port 5432 | Run `docker compose up -d` and wait for healthy status |
| `Connection refused` on port 6379 | Same as above for Redis |
| `Build failure — cannot find symbol` | Run `mvn clean` then `mvn install` |
| `Port 8080 already in use` | `lsof -i :8080` then kill the process, or change `server.port` in `application.yml` |
| Tests fail with Redis errors | Ensure embedded Redis port 6370 is free; check `application-test.yml` |
| `401 Unauthorized` on Swagger | No auth is configured — this should not happen. Check `application.yml` |
