# Autonomous Coworking Space

A self-adaptive system that monitors a simulated coworking space, detects energy problems, and adapts the power delivered to each room. It is a **MAPE-K** loop (Monitor → Analyze → Plan → Execute over shared Knowledge), where every component runs in its own Docker container and talks over MQTT, with InfluxDB as the knowledge base.

![MAPE-K overview](docs/images/mapek-overview.png)

## Requirements

| # | Requirement | Priority |
|---|-------------|----------|
| FR1 | **Scaling energy consumption**: scale the energy delivered to each room to its demand | High |
| FR2 | **Dynamic rooms**: discover new rooms, ignore removed ones | Medium |
| FR3 | **Energy loss avoidance**: cut power to rooms with anomalous consumption or an empty battery | Medium |
| FR4 | **Proactive scaling**: predict demand and act before the threshold is crossed | Low |

## Architecture

```
cwspace-environment (REST) ⇄ Node-RED ──MQTT home/sensors/#──▶ Telegraf ──▶ InfluxDB (Knowledge)
                                                                              │
     Analyzer (every 10 s) ◀──────────────────── queries ─────────────────────┤
        │ home/analyzer/{status,energyConsumption}                            │
        ▼                                                                     │
     Planner ◀──────────────────────────── queries ───────────────────────────┘
        │ home/planner_executor
        ▼
     Executor ──MQTT home/actuators/<room>──▶ Node-RED ──▶ cwspace-environment
```

![Components](docs/images/components.png)

Editable sources for the diagrams are in [docs/diagrams/](docs/diagrams/) (draw.io).

### Modules

| Module | Role | README |
|--------|------|--------|
| `cwspace-environment` | Node.js simulator of the rooms and the grid (managed system) | [README](cwspace-environment/README.md) |
| `cwspace-analyzer` | Detects symptoms from InfluxDB and publishes them | [README](cwspace-analyzer/README.md) |
| `cwspace-planner` | Reactive planner | [README](cwspace-planner/README.md) |
| `cwspace-proactive-planner` | Alternative planner using linear regression | [README](cwspace-proactive-planner/README.md) |
| `cwspace-executor` | Turns plans into actuator commands | [README](cwspace-executor/README.md) |

Infrastructure containers (no code here, configured by files at the repo root):

- **Mosquitto**: MQTT broker, `mosquitto.conf`.
- **Telegraf** (`Monitor`): subscribes to `home/sensors/#` and writes JSON payloads to the `room` measurement of the `telegraf` database, `telegraf.conf`.
- **InfluxDB 1.8** (`Knowledge`): shared time-series store.
- **Node-RED**: polls the simulator over HTTP and publishes sensor readings; subscribes to `home/actuators/<room>` and calls the simulator back. Flows are in `node-red-data/flows.json`.
- **Grafana**: dashboards, data in `grafana-data/`.

## MQTT topics

| Topic | Publisher | Subscriber | Payload |
|-------|-----------|------------|---------|
| `home/sensors/room<N>` | Node-RED | Telegraf | Sensor readings (`room0` is the grid) |
| `home/analyzer/energyConsumption` | Analyzer | Planner | `ENERGY_CONSUMPTION_ADAPTATION_REQUESTED` symptom |
| `home/analyzer/status` | Analyzer | Planner | `STATUS_WARNING` symptom |
| `home/planner_executor` | Planner | Executor | JSON array of per-room adaptation messages |
| `home/actuators/room<N>` | Executor | Node-RED | `{parameter, value}` |

## Rooms

The simulator ships with a grid (`room`, id 0) and five rooms (`room-1` to `room-5`, ids 1-5) defined in [cwspace-environment/config/default.json](cwspace-environment/config/default.json). In MQTT and InfluxDB they appear as `room1` to `room5`.

- **Adding a room**: add it to the simulator config, then add a Node-RED sensing/acting flow for it. Telegraf's wildcard picks the new topic up with no change.
- **Removing a room**: the Planner and the status check only look at rooms that published within the last 7 days, so a room that stops publishing eventually drops out. The energy check in the Analyzer has no time filter and keeps using the last known value, so an old room can linger in that check.

## Services and ports

| Service | Container | Port |
|---------|-----------|------|
| Mosquitto | `mosquitto_container` | 1883 (MQTT), 9001 (WebSocket) |
| InfluxDB | `Knowledge` | 8086 |
| Telegraf | `Monitor` | none |
| Analyzer | `Analyzer` | none |
| Planner | `Planner` | none |
| Proactive planner | `Planner_Advanced` | none (service disabled by default) |
| Executor | `Executor` | none |
| Environment simulator | `web` | 8000 |
| Node-RED | `node-red` | 1880 |
| Grafana | `grafana_container` | 3000 |

InfluxDB credentials are plain values in `docker-compose.yml` (a demo setup, change them for anything else).

## Running

The Java images build themselves (multi-stage Maven build, Java 21), so there is nothing to pre-build:

```bash
docker compose build
docker compose up -d
docker compose down
```

Unit tests run per module with `mvn test` (JDK 21).

After startup: Grafana at http://localhost:3000, Node-RED at http://localhost:1880, InfluxDB at http://localhost:8086.

The Java components read their settings from environment variables (`MQTT_HOST`, `MQTT_PORT`, `INFLUX_URL`, `INFLUX_DB`, `INFLUX_USER`, `INFLUX_PASSWORD`; the password has no default). Compose sets them; without them the defaults point at `localhost`.

## Choosing the planner

`docker-compose.yml` runs the reactive planner. The proactive one is in the file as a commented-out `cwspace-planner-advanced` service. To switch, comment out `cwspace-planner` and uncomment it: both consume the same symptoms, so running both would produce two plans per symptom.

## License

See [LICENSE](LICENSE).
