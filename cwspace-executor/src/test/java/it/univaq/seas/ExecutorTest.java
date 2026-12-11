package it.univaq.seas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExecutorTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String ENERGY = "{\"message\":\"EnergyAdaptation\",\"roomId\":1,\"topic\":\"home/sensors/room1\","
            + "\"batteryOutput\":320,\"batteryInput\":null,\"status\":null}";

    @Test
    void energyAdaptationSetsBatteryOutputOnTheActuatorTopic() throws Exception {
        List<Map.Entry<String, String>> commands = Executor.toCommands("[" + ENERGY + "]");

        assertEquals(1, commands.size());
        assertEquals("home/actuators/room1", commands.get(0).getKey());
        JsonNode payload = MAPPER.readTree(commands.get(0).getValue());
        assertEquals("batteryOutput", payload.get("parameter").asText());
        assertEquals(320, payload.get("value").asInt());
    }

    @Test
    void negativeValuesAreClampedToZero() throws Exception {
        String plan = ENERGY.replace("320", "-40");
        JsonNode payload = MAPPER.readTree(Executor.toCommands("[" + plan + "]").get(0).getValue());
        assertEquals(0, payload.get("value").asInt());
    }

    @Test
    void statusAdaptationTurningRoomOffSetsStatus() throws Exception {
        String plan = "[{\"message\":\"StatusAdaptation\",\"roomId\":3,\"topic\":\"home/sensors/room3\","
                + "\"batteryInput\":0,\"batteryOutput\":null,\"status\":0}]";
        List<Map.Entry<String, String>> commands = Executor.toCommands(plan);

        assertEquals(1, commands.size());
        assertEquals("home/actuators/room3", commands.get(0).getKey());
        JsonNode payload = MAPPER.readTree(commands.get(0).getValue());
        assertEquals("status", payload.get("parameter").asText());
        assertEquals(0, payload.get("value").asInt());
    }

    @Test
    void fieldNotSetByThePlannerProducesNoCommand() throws Exception {
        // an energy plan whose batteryOutput is null has nothing to send
        String plan = ENERGY.replace("\"batteryOutput\":320", "\"batteryOutput\":null");
        assertTrue(Executor.toCommands("[" + plan + "]").isEmpty());
    }

    @Test
    void oneCommandPerRoom() throws Exception {
        String second = ENERGY.replace("room1", "room2");
        assertEquals(2, Executor.toCommands("[" + ENERGY + "," + second + "]").size());
    }
}
