# cwspace-proactive-planner

An alternative to [cwspace-planner](../cwspace-planner/README.md). Same MQTT contract, same status policy, but the energy policy plans on a **predicted** demand instead of the latest one.

## How it differs

On `ENERGY_CONSUMPTION_ADAPTATION_REQUESTED`, for every active room:

1. `RoomDaoImpl.getMeanEnergyDemand` runs `SELECT mean(energyDemand) FROM room WHERE topic = '<topic>' GROUP BY time(10m)`. This gives a series of 10-minute averages over the whole retention of the room.
2. `Utility.valuePredictor` fits a least-squares line `ŷ = a + b·x` over that series (`x` = bucket index) and evaluates it at `x = n`, the next bucket.
3. The predicted value + 20 % becomes the room's target, then the same "subtract 10 from each room until under the grid output" loop as the reactive planner runs.

The regression runs when a symptom arrives, not on its own 10-minute timer. The 10 minutes is only the bucket size. The `STATUS_WARNING` handling is identical to the reactive planner.

## Notes

- In `docker-compose.yml` it is a commented-out service (`cwspace-planner-advanced`). Disable `cwspace-planner` when enabling it, since both consume the same topics.
- Plain Java 21 app (no Spring), same settings as the reactive planner.
- With a single 10-minute bucket (or none), the regression is degenerate (`NaN`, which becomes 0); there's no guard for that.

## Build and run

```bash
mvn test                 # unit tests (JDK 21)
mvn package              # target/cwspace-proactive-planner.jar
```

The Dockerfile builds the jar itself.
