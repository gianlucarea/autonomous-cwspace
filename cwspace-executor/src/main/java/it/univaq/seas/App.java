package it.univaq.seas;

import it.univaq.seas.mqtt.MqttBus;

public class App {
    public static void main(String[] args) {
        new Executor(new MqttBus("cwspace-executor", Config.mqttHost(), Config.mqttPort())).start();
    }
}
