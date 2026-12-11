# cwspace-planner

The reactive **Plan** step. A plain Java 21 app (no Spring) that subscribes to the Analyzer's symptoms, reads current room data from InfluxDB and publishes an adaptation plan (`Planner.java`).

![Analyzer to Planner sequence](../docs/images/sequence-analyzer-planner.png)

## Symptoms and policies

| Symptom (topic) | Policy (`controller/EnergyService.java`) | Plan sent |
|-----------------|-------------------------------------------|-----------|
| `ENERGY_CONSUMPTION_ADAPTATION_REQUESTED` (`home/analyzer/energyConsumption`) | Each active room gets its `energyDemand` + 20 %. While the total is `>= alert` (the grid output), subtract 10 from each room in turn. | Per room: new `batteryOutput`, `message = "EnergyAdaptation"` |
| `STATUS_WARNING` (`home/analyzer/status`) | Rooms named in the symptom are switched off: `status = 0`, `batteryInput = 0`. | Per room: `status` and `batteryInput`, `message = "StatusAdaptation"` |

A room switched off this way stays off until its `status` is reset manually in the simulator.

Plans go to `home/planner_executor` as a JSON array. The Executor decides which fields reach the actuators.

## Notes

- Room data comes from `RoomDaoImpl.getRoomData()`: latest values of every room that published in the last 7 days.
- The energy policy keeps every room's output at 10 or more, so a grid output below `10 x rooms` cannot be met.
- Settings come from `MQTT_HOST`, `MQTT_PORT`, `INFLUX_URL`, `INFLUX_DB`, `INFLUX_USER`, `INFLUX_PASSWORD`.

## Build and run

```bash
mvn test                 # unit tests (JDK 21)
mvn package              # target/cwspace-planner.jar
```

The Dockerfile builds the jar itself.
