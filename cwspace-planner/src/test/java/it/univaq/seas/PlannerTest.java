package it.univaq.seas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.univaq.seas.dao.RoomDao;
import it.univaq.seas.model.RoomData;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PlannerTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static RoomData room(int id, int demand) {
        RoomData r = new RoomData();
        r.setRoomId(id);
        r.setTopic("home/sensors/room" + id);
        r.setEnergyDemand(demand);
        r.setBatteryInput(40);
        r.setStatus(true);
        return r;
    }

    private static Planner plannerWith(RoomData... rooms) {
        RoomDao dao = () -> List.of(rooms);
        return new Planner(null, dao);
    }

    @Test
    void energySymptomProducesBatteryOutputPlan() throws Exception {
        String plan = plannerWith(room(1, 100)).plan(
                "{\"symptomId\":\"ENERGY_CONSUMPTION_ADAPTATION_REQUESTED\",\"alert\":5000,\"rooms\":null}");

        JsonNode first = MAPPER.readTree(plan).get(0);
        assertEquals("EnergyAdaptation", first.get("message").asText());
        assertEquals("home/sensors/room1", first.get("topic").asText());
        assertEquals(120, first.get("batteryOutput").asInt());
        assertEquals(true, first.get("status").isNull());
    }

    @Test
    void statusSymptomSwitchesTheNamedRoomOff() throws Exception {
        String plan = plannerWith(room(1, 100), room(2, 100)).plan(
                "{\"symptomId\":\"STATUS_WARNING\",\"alert\":0,\"rooms\":[\"home/sensors/room2\"]}");

        JsonNode plans = MAPPER.readTree(plan);
        assertEquals(1, plans.size());
        assertEquals("StatusAdaptation", plans.get(0).get("message").asText());
        assertEquals(0, plans.get(0).get("status").asInt());
        assertEquals(0, plans.get(0).get("batteryInput").asInt());
    }

    @Test
    void unhandledSymptomIsIgnored() throws Exception {
        assertNull(plannerWith().plan("{\"symptomId\":\"BATTERY_EMPTY_LEVEL_WARNING\",\"alert\":5,\"rooms\":[]}"));
    }

    @Test
    void malformedPayloadIsAnError() {
        assertThrows(Exception.class, () -> plannerWith().plan("not json"));
    }
}
