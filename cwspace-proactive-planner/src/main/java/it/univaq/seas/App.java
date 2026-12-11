package it.univaq.seas;

import it.univaq.seas.daoImpl.RoomDaoImpl;
import it.univaq.seas.mqtt.MqttBus;

public class App {
    public static void main(String[] args) {
        MqttBus bus = new MqttBus("cwspace-proactive-planner", Config.mqttHost(), Config.mqttPort());
        new Planner(bus, new RoomDaoImpl()).start();
    }
}
