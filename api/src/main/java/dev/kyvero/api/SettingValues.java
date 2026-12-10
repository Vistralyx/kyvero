package dev.kyvero.api;

public interface SettingValues {
    <T> T get(Setting<T> setting);
}
