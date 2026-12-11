package it.univaq.seas;

/** Runtime settings, read from environment variables so the same jar runs in Docker and locally. */
public final class Config {

    private Config() {
    }

    public static String mqttHost() {
        return env("MQTT_HOST", "localhost");
    }

    public static int mqttPort() {
        return Integer.parseInt(env("MQTT_PORT", "1883"));
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
