# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A MAPE-K self-adaptive system for a simulated coworking space (energy per room). Everything runs as Docker containers wired together over MQTT (Mosquitto) with InfluxDB 1.8 as the shared Knowledge store. See the root `README.md` (architecture, MQTT topics, ports) and each module's own `README.md` (behaviour, thresholds, known problems). Diagrams are in `docs/`.

Data flow: `cwspace-environment` (Express room simulator) ↔ Node-RED (HTTP↔MQTT bridge) → `home/sensors/#` → Telegraf → InfluxDB → **Analyzer** (every 10 s) → `home/analyzer/*` symptoms → **Planner** (queries InfluxDB again) → `home/planner_executor` → **Executor** → `home/actuators/#` → Node-RED → environment.

## Modules

Each top-level `cwspace-*` dir is an independent project, not a multi-module build:

- `cwspace-analyzer`, `cwspace-executor`: plain Java 21, Maven, shaded jar (`target/<name>.jar`).
- `cwspace-planner`, `cwspace-proactive-planner`: plain Java 21 (Spring was dropped; it never ran). Same package layout (`it.univaq.seas`); the proactive one adds `RoomDataRegression` (linear regression over 10-min averages). They are meant as alternatives and share most code, so a planner fix usually needs applying to both copies.
- `cwspace-environment`: Node.js/Express, no tests. Initial rooms (grid + 5 rooms) come from `config/default.json`; each `Room` registers its own router. room-0 is the grid (battery only).
- `node-red-data/`, `grafana-data/`, `telegraf.conf`, `mosquitto.conf`: volume-mounted config; Node-RED flows live in `node-red-data/`.

## Commands

```bash
# Java module (run inside the module dir; JDK 21)
mvn test
mvn package                  # target/cwspace-<name>.jar (shaded)

# Whole stack (the Java images build their own jars)
docker compose build
docker compose up -d
docker compose logs -f Analyzer   # containers: Analyzer, Planner, Executor, Monitor, Knowledge, web, node-red

# Environment simulator standalone
cd cwspace-environment && npm install && node index.js   # port 8000
```

Java modules read config from env vars (`MQTT_HOST`, `INFLUX_URL`, `INFLUX_PASSWORD`, ...), see the module READMEs. Each module has its own `mqtt/MqttBus` copy (HiveMQ client). `target/` is still committed to git, so local builds show up as diffs. Tests exist for the Java modules only.

## Gotchas

- Only the reactive planner is enabled in `docker-compose.yml`; the proactive one is a commented-out service. Enable one, never both.
- Adding a room needs no code change on the managing side, but its id/name must exist in `cwspace-environment/config/default.json`. Removed rooms only drop out after the 7-day window in `getRoomData()`; the Analyzer's energy check has no time filter.
- `STATUS_WARNING` marks a room inactive until `status` is reset manually.
- Default InfluxDB credentials are hardcoded in `docker-compose.yml`; this is a demo setup.
