# FleetProof Backend

Spring Boot REST API for the FleetProof platform. The application uses Java 21, Gradle, Spring Data JPA, MySQL/H2 and Springdoc OpenAPI.

## Local development

Local execution uses the in-memory H2 database by default:

```powershell
.\gradlew.bat bootRun
```

Swagger UI:

```text
http://localhost:8080/swagger-ui/index.html
```

OpenAPI document:

```text
http://localhost:8080/v3/api-docs
```

## Tests

```powershell
.\gradlew.bat test
```

## Railway production configuration

The Railway service must define:

```text
SPRING_PROFILES_ACTIVE=prod
DB_URL=jdbc:mysql://<host>:<port>/<database>?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
DB_USERNAME=<mysql-user>
DB_PASSWORD=<mysql-password>
DB_DRIVER=com.mysql.cj.jdbc.Driver
JPA_DDL_AUTO=update
APP_CORS_ALLOWED_ORIGINS=https://blip-fleetproof.netlify.app
```

When Railway provides MySQL variables, use references instead of copying secrets where possible. `application-prod.properties` intentionally has no H2 fallback, so a production deployment fails clearly when MySQL is not configured instead of silently losing data in memory.

The service domain must target port `8080`. Railway can still override it through `PORT`.

## Production verification

After deployment, verify:

```text
https://<railway-domain>/v3/api-docs
https://<railway-domain>/swagger-ui/index.html
https://<railway-domain>/api/v1/users
```

User responses never expose password hashes. Authentication uses:

```http
POST /api/v1/users/sign-in
```

Report source assessment uses:

```http
GET /api/v1/reports/source-checks?plate=ABC-123&version=1
```

Official SUNARP, SAT, CITV and SOAT credentials are not configured in this repository. The endpoint therefore reports those providers as unavailable and does not fabricate findings.

## IoT telemetry and incident workflow

FleetProof accepts simulated or physical-device telemetry through the same backend used by the web application. Register the device and its vehicle-specific thresholds before sending readings:

```http
POST /api/v1/telemetry-devices
POST /api/v1/telemetry-readings
GET  /api/v1/telemetry-readings?vehicleId={vehicleId}&limit=50
GET  /api/v1/vehicles/{vehicleId}/telemetry/latest
GET  /api/v1/cases/{caseId}/activities
POST /api/v1/cases/{caseId}/activities
```

Temperature, maximum speed, minimum battery voltage and harsh movement are evaluated in the application layer. A normal reading is persisted without creating an alert. A critical reading creates an alert and resolution case, and consecutive readings with the same risk combination reuse that incident. A new incident can be opened after the vehicle returns to normal or the risk combination changes.

The incident actions are `ASSIGN`, `CONTACT_DRIVER`, `DRIVER_RESPONDED`, `DRIVER_NO_RESPONSE`, `ESCALATE`, `REQUEST_ASSISTANCE`, `RECORD_SOLUTION`, `RESOLVE` and `CLOSE`. Every action is persisted with actor, responsible person, description and timestamp. A case must be resolved before it can be closed.

Import [`docs/FleetProof-IoT.postman_collection.json`](docs/FleetProof-IoT.postman_collection.json) into Postman. Create a user, fleet and vehicle first, set the collection variables, then execute the requests in numeric order. Route-deviation detection is intentionally not claimed: the current domain has no expected-route or geofence model against which GPS positions can be evaluated.

## Per-plate monitoring subscriptions

Each subscription now includes `vehicleId` and covers one plate. The account may hold multiple subscriptions with different weekly, monthly or annual frequencies. Personal prices are PEN 9.00, 25.00 and 190.00 per plate and period. Company accounts qualify for 20% off after registering at least five vehicles: PEN 7.20, 20.00 and 152.00. The server validates ownership, the registered vehicle count and the submitted tariff. Discounts apply when a plan is confirmed; existing amounts are not retroactively changed.

Deploy backend and frontend together. With `JPA_DDL_AUTO=update`, Hibernate adds nullable `subscriptions.vehicle_id` and a unique `(user_id, vehicle_id)` constraint. Existing rows retain null linkage until the user explicitly assigns their previous plan to a plate. No subscription rows are deleted. If automatic schema updates are disabled, apply those two additive schema changes before deploying.

Starting or resuming periodic monitoring requires an active plan for that plate. A background task checks active monitorings every minute, creates the first report on its next pass and then uses the last completed cycle plus the plate's calendar week/month/year. Reports appear in the existing report history; no email or external payment provider is introduced. Paused monitorings are skipped. `app.monitoring.poll-milliseconds` optionally controls the polling interval. User-row locking and an atomic report/cycle transaction prevent duplicate scheduler runs for the same account across instances.
