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

    public static String influxUrl() {
        return env("INFLUX_URL", "http://localhost:8086");
    }

    public static String influxDatabase() {
        return env("INFLUX_DB", "telegraf");
    }

    public static String influxUser() {
        return env("INFLUX_USER", "telegraf");
    }

    /** No default on purpose: a missing password must fail at startup, not at the first query. */
    public static String influxPassword() {
        String value = System.getenv("INFLUX_PASSWORD");
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("INFLUX_PASSWORD is not set");
        }
        return value;
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
