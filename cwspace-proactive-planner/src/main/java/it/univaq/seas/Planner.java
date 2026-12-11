package it.univaq.seas;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.univaq.seas.controller.EnergyService;
import it.univaq.seas.dao.RoomDao;
import it.univaq.seas.model.Message;
import it.univaq.seas.model.RoomData;
import it.univaq.seas.model.RoomDataRegression;
import it.univaq.seas.model.Symptom;
import it.univaq.seas.mqtt.MqttBus;

import java.util.ArrayList;
import java.util.List;

import static it.univaq.seas.utility.Utility.convertMessageToJSONString;

/**
 * Proactive planner: like the reactive one, but plans energy on the predicted demand. Turns Analyzer symptoms into an adaptation plan for the Executor.
 *
 * @author gianlucarea
 */
public class Planner {

    static final String ENERGY_SYMPTOM = "ENERGY_CONSUMPTION_ADAPTATION_REQUESTED";
    static final String STATUS_SYMPTOM = "STATUS_WARNING";
    static final String PLAN_TOPIC = "home/planner_executor";

    private static final System.Logger LOG = System.getLogger(Planner.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final MqttBus bus;
    private final RoomDao roomDao;

    public Planner(MqttBus bus, RoomDao roomDao) {
        this.bus = bus;
        this.roomDao = roomDao;
    }

    public void start() {
        bus.subscribe("home/analyzer/status", this::onSymptom);
        bus.subscribe("home/analyzer/energyConsumption", this::onSymptom);
        bus.connect();
    }

    private void onSymptom(String topic, String payload) {
        LOG.log(System.Logger.Level.INFO, "Symptom on {0}: {1}", topic, payload);
        try {
            String plan = plan(payload);
            if (plan != null) {
                bus.publish(PLAN_TOPIC, plan);
            }
        } catch (Exception e) {
            LOG.log(System.Logger.Level.ERROR, "Could not plan for " + payload, e);
        }
    }

    /** Returns the JSON plan for a symptom, or null if the symptom is not one this planner handles. */
    String plan(String symptomJson) throws JsonProcessingException {
        Symptom symptom = MAPPER.readValue(symptomJson, Symptom.class);
        return switch (symptom.symptomId()) {
            case ENERGY_SYMPTOM -> planConsumption(roomDao.getRoomDataRegression(), symptom.alert());
            case STATUS_SYMPTOM -> planStatus(roomDao.getRoomData(), symptom.rooms());
            default -> {
                LOG.log(System.Logger.Level.WARNING, "Ignoring unhandled symptom {0}", symptom.symptomId());
                yield null;
            }
        };
    }

    static String planConsumption(List<RoomDataRegression> rooms, int gridOutput) {
        List<Message> messages = new ArrayList<>();
        for (RoomData room : EnergyService.energyConsumptionPredPolicy(rooms, gridOutput)) {
            Message message = new Message();
            message.setRoomId(room.getRoomId());
            message.setBatteryOutput(room.getBatteryOutput());
            message.setTopic(room.getTopic());
            message.setMessage("EnergyAdaptation");
            messages.add(message);
        }
        return convertMessageToJSONString(messages);
    }

    static String planStatus(List<RoomData> rooms, List<String> topics) {
        List<Message> messages = new ArrayList<>();
        for (RoomData room : EnergyService.energyStatusPolicy(rooms, topics == null ? List.of() : topics)) {
            Message message = new Message();
            message.setRoomId(room.getRoomId());
            message.setBatteryInput(room.getBatteryInput());
            message.setTopic(room.getTopic());
            message.setMessage("StatusAdaptation");
            message.setStatus(room.isStatus() ? 1 : 0);
            messages.add(message);
        }
        return convertMessageToJSONString(messages);
    }
}
