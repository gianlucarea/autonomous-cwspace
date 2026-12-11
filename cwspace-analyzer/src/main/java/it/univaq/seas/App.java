package it.univaq.seas;

import it.univaq.seas.daoImpl.RoomDaoImpl;
import it.univaq.seas.job.Scheduler;
import it.univaq.seas.mqtt.MqttBus;
import it.univaq.seas.serviceImpl.RoomServiceImpl;

public class App {
    public static void main(String[] args) {
        MqttBus bus = new MqttBus("cwspace-analyzer", Config.mqttHost(), Config.mqttPort());
        bus.connect();
        Scheduler.schedule(new RoomServiceImpl(bus, new RoomDaoImpl()));
    }
}
