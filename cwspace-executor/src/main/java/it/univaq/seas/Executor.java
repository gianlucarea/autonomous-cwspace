package it.univaq.seas;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.univaq.seas.mqtt.MqttBus;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Turns the Planner's adaptation plan into actuator commands.
 *
 * @author gianlucarea
 */
public class Executor {

    private static final System.Logger LOG = System.getLogger(Executor.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final MqttBus bus;

    public Executor(MqttBus bus) {
        this.bus = bus;
    }

    public void start() {
        bus.subscribe("home/planner_executor", this::onPlan);
        bus.connect();
    }

    private void onPlan(String topic, String payload) {
        LOG.log(System.Logger.Level.INFO, "Plan on {0}: {1}", topic, payload);
        try {
            for (Map.Entry<String, String> command : toCommands(payload)) {
                bus.publish(command.getKey(), command.getValue());
            }
        } catch (Exception e) {
            LOG.log(System.Logger.Level.ERROR, "Could not execute plan " + payload, e);
        }
    }

    /**
     * Maps a plan (JSON array, one object per room) to actuator commands as (topic, payload) pairs.
     * Energy adaptations, or rooms still on, set batteryOutput; a StatusAdaptation that turns a room off sets status.
     */
    static List<Map.Entry<String, String>> toCommands(String plan) throws JsonProcessingException {
        List<Map.Entry<String, String>> commands = new ArrayList<>();
        for (JsonNode room : MAPPER.readTree(plan)) {
            boolean energy = "EnergyAdaptation".equals(room.get("message").asText());
            JsonNode status = room.get("status");
            boolean roomOff = status != null && !status.isNull() && status.asInt() == 0;
            String parameter = (energy || !roomOff) ? "batteryOutput" : "status";

            // The planner leaves fields that don't apply to this message type as null.
            JsonNode value = room.get(parameter);
            if (value == null || value.isNull()) {
                continue;
            }
            ExecutionData data = new ExecutionData();
            data.setParameter(parameter);
            data.setValue(Math.max(value.asInt(), 0));
            commands.add(new AbstractMap.SimpleEntry<>(
                    room.get("topic").asText().replace("sensors", "actuators"),
                    MAPPER.writeValueAsString(data)));
        }
        return commands;
    }
}
