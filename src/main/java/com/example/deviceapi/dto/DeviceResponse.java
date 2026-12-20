package com.example.deviceapi.dto;

import com.example.deviceapi.entity.Device;
import com.example.deviceapi.entity.DeviceState;
import java.time.Instant;
import java.util.UUID;

public record DeviceResponse(UUID id, String name, String brand, DeviceState state, Instant creationTime) {

    public static DeviceResponse createFrom(Device device) {
        return new DeviceResponse(device.getId(), device.getName(), device.getBrand(),
                device.getState(), device.getCreationTime());
    }
}
