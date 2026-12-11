package it.univaq.seas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.univaq.seas.dao.RoomDao;
import it.univaq.seas.model.RoomData;
import it.univaq.seas.model.RoomDataRegression;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PlannerTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static RoomDataRegression room(int id, Integer... history) {
        RoomDataRegression r = new RoomDataRegression();
        r.setRoomId(id);
        r.setTopic("home/sensors/room" + id);
        r.setStatus(true);
        r.setEnergyDemandHistory(List.of(history));
        return r;
    }

    private static Planner plannerWith(List<RoomDataRegression> regression, List<RoomData> plain) {
        RoomDao dao = new RoomDao() {
            public List<RoomData> getRoomData() { return plain; }
            public List<RoomDataRegression> getRoomDataRegression() { return regression; }
        };
        return new Planner(null, dao);
    }

    @Test
    void energySymptomPlansOnPredictedDemand() throws Exception {
        Planner planner = plannerWith(List.of(room(1, 100, 200, 300)), List.of());

        String plan = planner.plan("{\"symptomId\":\"ENERGY_CONSUMPTION_ADAPTATION_REQUESTED\",\"alert\":5000,\"rooms\":null}");

        JsonNode first = MAPPER.readTree(plan).get(0);
        assertEquals("EnergyAdaptation", first.get("message").asText());
        assertEquals(480, first.get("batteryOutput").asInt());
    }

    @Test
    void statusSymptomSwitchesTheNamedRoomOff() throws Exception {
        RoomData r = new RoomData();
        r.setRoomId(2);
        r.setTopic("home/sensors/room2");
        r.setStatus(true);
        r.setBatteryInput(40);
        Planner planner = plannerWith(List.of(), List.of(r));

        String plan = planner.plan("{\"symptomId\":\"STATUS_WARNING\",\"alert\":0,\"rooms\":[\"home/sensors/room2\"]}");

        JsonNode first = MAPPER.readTree(plan).get(0);
        assertEquals("StatusAdaptation", first.get("message").asText());
        assertEquals(0, first.get("status").asInt());
    }

    @Test
    void unhandledSymptomIsIgnored() throws Exception {
        assertNull(plannerWith(List.of(), List.of()).plan("{\"symptomId\":\"BATTERY_FULL_LEVEL_WARNING\",\"alert\":9,\"rooms\":[]}"));
    }
}
