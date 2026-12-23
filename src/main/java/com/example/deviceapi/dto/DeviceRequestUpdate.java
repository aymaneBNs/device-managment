package com.example.deviceapi.dto;

import com.example.deviceapi.entity.DeviceState;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// every field is optional, a missing field is left unchanged
public record DeviceRequestUpdate(
        // regex to not accept Empty values
        @Pattern(regexp = ".*\\S.*", message = "must not be blank") @Size(max = 255) String name,
        @Pattern(regexp = ".*\\S.*", message = "must not be blank") @Size(max = 255) String brand,
        DeviceState state) {
}
