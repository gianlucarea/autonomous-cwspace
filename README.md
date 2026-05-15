# Autonomous Coworking Space

An autonomic system that monitors a coworking space, detects energy anomalies, and continuously self-adapts using a **MAPE-K feedback loop** deployed as Docker containers. The entire managing system communicates over MQTT and stores time-series data in InfluxDB.


## Table of Contents

- [Requirements](#requirements)
- [System Architecture](#system-architecture)
- [Managed System](#managed-system)
- [MAPE-K Components](#mape-k-components)
- [Symptoms & Adaptation Policies](#symptoms--adaptation-policies)
- [Proactive Planner](#proactive-planner)
- [MQTT Topics](#mqtt-topics)
- [Dynamic Room Management](#dynamic-room-management)
- [Services & Ports](#services--ports)
- [Configuration](#configuration)
- [Running](#running)
- [Documentation](#documentation)


## Requirements

### Functional

| # | Requirement | Priority |
|---|-------------|----------|
| FR1 | **Scaling Energy Consumption** — scale the energy delivered to each room according to its demand | High |
| FR2 | **Room Dynamic Management** — autonomously discover new rooms and ignore removed rooms | Medium |
| FR3 | **Energy Loss Avoidance** — detect anomalies in socket consumption or battery state and prevent energy loss | Medium |
| FR4 | **Proactive Scaling** — learn energy consumption trends and act before a threshold is crossed | Low |

### Non-Functional

- **Scalability** — adding/removing rooms requires no code changes
- **High-Performance Time-Series DB** — large volumes of sensor data with real-time aggregation queries
- **Reusability** — each component is independently containerised and replaceable
- **Cross-platform** — runs on any host with Docker

## System Architecture

The system implements a **MAPE-K** (Monitor → Analyze → Plan → Execute + shared Knowledge) control loop. Each component runs in its own Docker container and communicates through the central Mosquitto MQTT broker.

```bash
┌─────────────────────── Managed System ─────────────────────────┐
│  cwspace-environment (Node.js)   ←→   Node-RED                 │
│     REST: room state & actuation       MQTT sensor/actuator sim │
└──────────────────────────┬─────────────────────────────────────┘
                           │  MQTT  home/sensors/#
                    Mosquitto Broker
                           │
                        Telegraf (Monitor)
                           │  writes
                        InfluxDB (Knowledge)
                           │  queries
                        Analyzer (Java, every 10 s)
                           │  publishes symptoms  home/analyzer/#
                        Mosquitto Broker
                           │
                        Planner (Spring Boot)
                           │  publishes plan  home/planner_executor
                        Mosquitto Broker
                           │
                        Executor (Java)
                           │  publishes commands  home/actuators/#
                        Mosquitto Broker
                           │
                     Node-RED → cwspace-environment
```

See [Documentation/Diagrams/](Documentation/Diagrams/) for full architecture, component, and sequence diagrams.

## Managed System

The managed environment consists of simulated **office rooms** (room-1 through room-4) and a **shared power grid** (room-0). Each room exposes the following sensor fields:

| Field | Description |
|-------|-------------|
| `batteryLevel` | Percentage charge level of the room battery |
| `batteryInput` | Energy flow entering the battery from the grid (W) |
| `batteryOutput` | Energy flow exiting the battery to the room sockets (W) |
| `status` | Room health flag (`1` = OK, `0` = fault) |
| `energyDemand` | Simulated total energy requested by all sockets |
| `sockets` | Number of electrical sockets in the room |

**room-0** represents the energy grid (battery only, no sockets).

The managed system is simulated by two containers:

- **cwspace-environment** (`web`, port 8000) — Node.js/Express application that holds the state of all rooms and exposes REST endpoints for reading sensors and receiving actuator commands.
- **node-red** (port 1880) — polls the environment via HTTP and forwards sensor readings to MQTT; relays actuator commands from MQTT back to the environment.

## MAPE-K Components

### Monitor — Telegraf

Telegraf subscribes to `home/sensors/#` and writes every message directly into InfluxDB. It was chosen for its native InfluxDB integration and zero-code configuration via `telegraf.conf`.

--- 

### Knowledge — InfluxDB 1.8

Central time-series database (container: `Knowledge`, port 8086). Stores all room sensor data and serves as the shared knowledge accessible by both the Analyzer and the Planner.

---

### Analyzer — Java (`cwspace-analyzer/`)

A multi-threaded Java application (container: `Analyzer`) scheduled to run every **10 seconds**. It queries InfluxDB for current room data, evaluates each room against defined thresholds, and publishes symptom messages to the MQTT broker for the Planner.

--- 

### Planner — Spring Boot (`cwspace-planner/`)

A Spring Boot application (container: `Planner`, port 8081) that subscribes to symptom topics. On receiving a symptom it queries InfluxDB for room data, applies the relevant adaptation policy, and publishes a JSON adaptation plan to `home/planner_executor`.

---

### Executor — Java (`cwspace-executor/`)

A Java application (container: `Executor`) that subscribes to `home/planner_executor`. For each room in the plan it publishes updated parameter values to `home/actuators/<room>/…`, which Node-RED forwards to the environment simulator.

## Symptoms & Adaptation Policies

The Analyzer emits the following typed symptoms:

| Symptom | Trigger | Planner Response |
|---------|---------|-----------------|
| `ENERGY_CONSUMPTION_ADAPTATION_REQUESTED` | A room's `energyDemand` exceeds the grid output divided by the number of active rooms | Rescale `batteryOutput` for all affected rooms proportionally to their demand |
| `STATUS_WARNING` | Room consumes more than `sockets × max_per_socket`, **or** `batteryLevel == 0` | Mark room inactive; requires **manual** reset of `status` to re-enable |
| `BATTERY_EMPTY_LEVEL_WARNING` | Battery critically low | Adjust input/output to protect the battery |
| `BATTERY_FULL_LEVEL_WARNING` | Battery at full capacity | Reduce input to avoid overcharge |


## Proactive Planner

An alternative planner (`cwspace-proactive-planner/`, container: `Planner_Advanced`, port 8082) replaces the reactive approach with **simple linear regression** to predict future energy demand before a threshold is breached.

Every 10 minutes it queries InfluxDB for the average `energyDemand` of each room and fits a regression model:

$$\hat{Y} = a + bX$$

where $X$ is the time index (interval $t_{-n}$ to $t_0$) and $Y$ is the energy demand. The predicted next value is used to trigger adaptation early, yielding smoother and more continuous `batteryOutput` adjustments compared to the discontinuous spikes of the reactive planner.

**To switch to the proactive planner**: in `docker-compose.yml`, comment out `cwspace-planner` and uncomment `cwspace-planner-advanced`.


## MQTT Topics

| Topic | Publisher | Subscriber | Description |
|-------|-----------|------------|-------------|
| `home/sensors/#` | Node-RED | Telegraf | All room sensor readings |
| `home/actuators/#` | Executor | Node-RED | Adaptation commands per room |
| `home/analyzer/status` | Analyzer | Planner | `STATUS_WARNING` symptom |
| `home/analyzer/energyConsumption` | Analyzer | Planner | `ENERGY_CONSUMPTION_ADAPTATION_REQUESTED` symptom |
| `home/planner_executor` | Planner | Executor | JSON adaptation plan (array of rooms + new parameter values) |


## Dynamic Room Management

- **Adding a room**: publish sensor data to `home/sensors/<newRoomId>`. Telegraf's wildcard subscription (`home/sensors/#`) automatically picks it up and stores readings in InfluxDB — no restarts needed. The room name and ID must be pre-configured in the environment simulator.
- **Removing a room**: the Analyzer uses a **time window** to scope its InfluxDB queries. A room that stops publishing will naturally fall outside the window and be ignored. It resumes as soon as it starts publishing again.


## Services & Ports

| Service | Container | Port(s) | Notes |
|---------|-----------|---------|-------|
| Mosquitto | `mosquitto_container` | 1883 (TCP), 9001 (WS) | MQTT broker |
| InfluxDB | `Knowledge` | 8086 | Time-series database |
| Telegraf | `Monitor` | — | No exposed port |
| Analyzer | `Analyzer` | — | No exposed port |
| Planner (reactive) | `Planner` | 8081 | Default; Spring Boot |
| Planner (proactive) | `Planner_Advanced` | 8082 | Optional; Spring Boot |
| Executor | `Executor` | — | No exposed port |
| cwspace-environment | `web` | 8000 | Node.js room simulator |
| Node-RED | `node-red` | 1880 | Sensor/actuator simulator |
| Grafana | `grafana_container` | 3000 | Monitoring dashboard |

If any port conflicts with your host, update the mapping in `docker-compose.yml`.


## Configuration

Volume-mapped configuration files:

| File | Container | Purpose |
|------|-----------|---------|
| [mosquitto.conf](mosquitto.conf) | Mosquitto | MQTT broker settings |
| [telegraf.conf](telegraf.conf) | Telegraf | MQTT input → InfluxDB output pipeline |
| [cwspace-environment/config/default.json](cwspace-environment/config/default.json) | web | Initial room state (capacity, battery level, sockets, etc.) |

InfluxDB credentials are set via environment variables in `docker-compose.yml` (defaults: admin `admin/secretpassword`, telegraf user `telegraf/secretpassword`). Change these before any public-facing deployment.


## Running

**Prerequisites**: [Docker](https://docs.docker.com/get-docker/) and [Docker Compose](https://docs.docker.com/compose/install/) (included with Docker Desktop).

Build all images:

```bash
docker-compose build
```

Start all containers in detached mode:

```bash
docker-compose up -d
```

Stop and remove all containers:

```bash
docker-compose down
```

After startup:

| Interface | URL |
|-----------|-----|
| Grafana dashboard | http://localhost:3000 |
| Node-RED editor | http://localhost:1880 |
| InfluxDB API | http://localhost:8086 |


## Documentation

- Full project report: [Documentation/Report.pdf](Documentation/Report.pdf)
- Architecture & component diagrams: [Documentation/Diagrams/](Documentation/Diagrams/)
- Result figures: [Documentation/Images/](Documentation/Images/)

