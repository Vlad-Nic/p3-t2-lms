# Observability (P3-OBS-002, P3-OBS-003, P3-OBS-004)

Prometheus scrapes `/actuator/prometheus` on every service every 15 seconds. Grafana loads the Prometheus data source and the **LMS Service Health** dashboard from files in this folder, so nothing is clicked together by hand.

## Run locally

Observability joins the main stack's `lms` network and scrapes each service by its container name, so start the stack first.

1. Add `GRAFANA_ADMIN_PASSWORD` to `infra/.env` (see `.env.example`). Compose refuses to start Grafana without it.
2. From `infra/`:

   ```powershell
   docker compose up --build -d
   docker compose -f compose.observability.yml up -d
   ```

3. Prometheus: http://localhost:9090/targets. Services that expose `/actuator/prometheus` show **UP**.
4. Grafana: http://localhost:3000, then **Dashboards > LMS > LMS Service Health**. Anyone can view; sign in as `admin` with `GRAFANA_ADMIN_PASSWORD` to edit or use Explore.
5. Jaeger: http://localhost:16686.

Stop with `docker compose -f compose.observability.yml down` (add `-v` to wipe stored metrics). Stop it before the main stack, since it uses the main stack's network.

## Ports scraped

| Service | Target |
|---|---|
| identity-service | identity-service:8081 |
| course-service | course-service:8082 |
| content-service | content-service:8083 |
| enrollment-assessment-service | enrollment-assessment-service:8084 |
| review-service | review-service:8085 |
| notification-reporting-service | notification-reporting-service:8086 |

A service only shows UP once it has `spring-boot-starter-actuator`, `micrometer-registry-prometheus`, and `prometheus` in `management.endpoints.web.exposure.include`, with `/actuator/prometheus` reachable without a token inside the network. Right now that is review-service and notification-reporting-service.

Services in the stack send traces to `http://jaeger:4318/v1/traces` (set with `OTLP_TRACING_ENDPOINT` in `docker-compose.yml`). A service run from your IDE or `spring-boot:run` uses the default `http://localhost:4318/v1/traces`, which Jaeger also publishes on your machine, but Prometheus won't scrape it.

## Messaging and resilience panels

- **Enrollment saga outcomes:** `lms_saga_outcomes_total{outcome, reason}`, counted by notification-reporting-service as it consumes `EnrollmentConfirmed` / `EnrollmentRejected` (after the transaction commits, duplicates excluded).
- **Kafka consumer lag:** `kafka_consumer_fetch_manager_records_lag_max`, from every Spring Kafka consumer that is scraped.
- **Circuit breaker state:** `resilience4j_circuitbreaker_state` from enrollment-assessment-service (CLOSED / HALF_OPEN / OPEN).
- **Events consumed:** `lms_events_consumed_total{type, duplicate}` from notification-reporting-service.

enrollment-assessment-service now allows `/actuator/prometheus` without a token, like review and notification, so Prometheus can scrape it inside the Docker network.

## Dashboard panels

Up/down per service, requests per second, 5xx error rate, p95 latency, 4xx rate, JVM heap, and active/pending DB connections. Actuator calls are left out of the request panels so Prometheus' own scrapes don't count as traffic.

p95 latency needs `management.metrics.distribution.percentiles-histogram.http.server.requests: true` in the service's `application.yml`. review-service and notification-reporting-service have it; other services should add it.

## Alerts

`prometheus/alerts.yml` defines the alert rules. Firing and pending alerts show on http://localhost:9090/alerts.

| Alert | Fires when | Severity |
|---|---|---|
| ServiceDown | a service can't be scraped for 1 minute | critical |
| HighErrorRate | more than 5% of requests return 5xx for 5 minutes | critical |
| HighLatencyP95 | p95 latency stays above 500 ms for 5 minutes | warning |
| JvmHeapHigh | heap stays above 90% of max for 5 minutes | warning |
| DbPoolWaiting | requests wait for a DB connection for 2 minutes | warning |
| CircuitBreakerOpen | a Resilience4j breaker stays open for 1 minute | critical |
| KafkaConsumerLagHigh | a consumer is over 100 records behind on a topic for 5 minutes | warning |

Services you haven't started show as ServiceDown, which is expected locally.

The rules have tests in `prometheus/alerts.test.yml`. Run them from the repo root:

```powershell
docker run --rm --entrypoint promtool -v "${PWD}/infra/observability/prometheus:/rules" -w /rules prom/prometheus:v3.5.0 test rules alerts.test.yml
```

## Tracing (P3-OBS-003)

Services send traces over OTLP to Jaeger at `http://localhost:4318/v1/traces` (override with `OTLP_TRACING_ENDPOINT`). Every request is sampled locally; set `TRACING_SAMPLING_PROBABILITY` lower in shared environments.

With tracing on, every JSON log line inside a request carries `traceId` and `spanId`, and error responses put the same `traceId` in `ApiError.traceId`. To follow a request, copy the `traceId` from a log line or an error body, then open Jaeger at http://localhost:16686 and paste it into the trace ID search at the top, or in Grafana open **Explore**, pick **Jaeger**, and choose the **TraceID** query type. The trace shows the HTTP call with its timing, status and route.

Jaeger keeps traces in memory, so they are gone after `docker compose down` or a restart.

A service needs `spring-boot-starter-opentelemetry` and the `management.tracing` / `management.opentelemetry` block from review-service's `application.yml`.

## Logs (P3-OBS-004)

Every service writes one ECS JSON object per log line to stdout. Two pipelines ship those lines:

- **Loki (always on):** Promtail discovers the main stack's containers through the Docker socket, parses each JSON line, and pushes it to Loki with `service`, `level` and `container` labels plus `traceId` and `requestId` as metadata. In Grafana open **Explore**, pick **Loki**, and query for example `{service="review-service"} |= "ERROR"` or `{container=~".+"} | json | traceId="<id>"`. A `traceId` links straight to Jaeger.
- **ELK (stage profile):** Filebeat reads the container log files, keeps only the `lms` project, decodes the JSON under `lms.*`, and sends it through Logstash into Elasticsearch (`lms-logs-YYYY.MM.dd`). A one-shot `kibana-setup` container imports the **LMS logs** data view and the **LMS service logs** saved search.

Filebeat reads Docker's `json-file` logs, so `docker-compose.yml` sets that logging driver (10 MB x 3 files per container) on every LMS service instead of relying on each machine's Docker default; Docker Desktop's default `local` driver can't be read from files.

**Local development only.** Promtail and Filebeat mount the Docker socket (`/var/run/docker.sock`) and Filebeat reads `/var/lib/docker/containers`, which gives them access to every container on the machine; Elasticsearch runs with `xpack.security.enabled: false` (no login, no TLS), and Grafana allows anonymous viewing. That is fine on a developer PC where every port is bound to `127.0.0.1`, but a shared or production setup needs Elasticsearch security on, a scoped log shipper (or a logging driver) instead of the raw socket, and Grafana without anonymous access.

ELK needs about 2 GB of extra memory, so it only starts with the `stage` profile:

```powershell
docker compose -f compose.observability.yml --profile stage up -d
```

Kibana: http://localhost:5601, then **Discover** and open **LMS service logs**. The same log line shows up in Grafana (Loki) and Kibana within a few seconds.

## Changing the dashboard

Edit `grafana/dashboards/service-health.json` and restart Grafana. Edits made in the Grafana UI are not saved, so export the JSON and commit it instead.
