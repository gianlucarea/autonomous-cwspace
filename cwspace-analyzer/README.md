# cwspace-analyzer

The **Analyze** step of the loop. A plain Java app (no framework) that reads the latest room data from InfluxDB and publishes symptoms to MQTT.

## Behaviour

A `ScheduledExecutorService` runs `EnergyConsuptionAdaptation` every **10 s** (`job/Scheduler.java`). A failed cycle is logged and the next one still runs. Each run does two checks:

| Check | Condition | Publishes |
|-------|-----------|-----------|
| `energyConsuptionAdaptation()` | Some active room's latest `energyDemand` is `>= grid batteryOutput / (number of series - 1)` | `ENERGY_CONSUMPTION_ADAPTATION_REQUESTED` on `home/analyzer/energyConsumption`, `alert` = grid output |
| `setStatus()` | An active room has `energyDemand >= sockets * 50`, or `batteryLevel == 0` | `STATUS_WARNING` on `home/analyzer/status`, `rooms` = affected topics |

The 50 W-per-socket limit is hardcoded in `RoomServiceImpl.setStatus()`. The simulator's sockets draw at most 25 W each.

`checkBatteryLessThan` / `checkBatteryGreaterThan` build `BATTERY_EMPTY_LEVEL_WARNING` / `BATTERY_FULL_LEVEL_WARNING` messages but never publish them, and nothing calls them. They are dead code and no planner handles those symptoms.

## Data access

`RoomDaoImpl` keeps one InfluxDB connection and queries the `room` measurement. URL, database, user and password come from `INFLUX_URL`, `INFLUX_DB`, `INFLUX_USER`, `INFLUX_PASSWORD` (set in `docker-compose.yml`). MQTT uses `MQTT_HOST` / `MQTT_PORT`. Only `getRoomData()` filters by time (`now() - 7d`); the energy check uses the last value of each series.

## Build and run

```bash
mvn test                 # unit tests (JDK 21)
mvn package              # target/cwspace-analyzer.jar
```

The Dockerfile builds the jar itself. MQTT goes through `mqtt/MqttBus` (HiveMQ client, MQTT 5, automatic reconnect).
