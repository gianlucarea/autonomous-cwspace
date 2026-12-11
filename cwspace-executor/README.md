# cwspace-executor

The **Execute** step. A plain Java MQTT client that turns a plan into actuator commands.

![Executor sequence](../docs/images/sequence-executor.png)

## Behaviour

Subscribes to `home/planner_executor`. The payload is a JSON array with one object per room. For each element (`Executor.execute`):

- `message == "EnergyAdaptation"`, or the room's `status` is not `0`: publishes `batteryOutput`.
- Otherwise (a `StatusAdaptation` that turns the room off): publishes `status`.

Each command goes to the room's sensor topic with `sensors` replaced by `actuators` (e.g. `home/sensors/room3` becomes `home/actuators/room3`), as `{"parameter": "...", "value": N}`. Negative values are clamped to 0, `null` parameters are skipped. Node-RED picks these up and calls the simulator.

## Build and run

```bash
mvn test                 # unit tests (JDK 21)
mvn package              # target/cwspace-executor.jar
```

The Dockerfile builds the jar itself. Settings: `MQTT_HOST`, `MQTT_PORT`.
