package com.example.deviceapi.entity;

import com.example.deviceapi.exception.DeviceConflictException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * A device. The business rules live here, not in the service, so no caller can bypass them:
 * there are no setters, a device can only be built through {@link #create} and changed through {@link #update}.
 * The schema is owned by Flyway (see db/migration), which repeats the stateless rules as CHECK constraints.
 */
@Entity
@Table(name = "devices")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Device {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String brand;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeviceState state;

    @Column(nullable = false, updatable = false)
    private Instant creationTime;

    // optimistic lock: incremented by Hibernate on every update, a concurrent writer fails at commit
    @Version
    private long version;

    private Device(String name, String brand, DeviceState state) {
        this.name = requireText(name, "name");
        this.brand = requireText(brand, "brand");
        this.state = requireState(state);
        // UTC, truncated to the precision of the timestamp(6) column so what we return is what is stored
        this.creationTime = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public static Device create(String name, String brand, DeviceState state) {
        return new Device(name, brand, state);
    }

    /**
     * Applies the non-null arguments. A device in use keeps its name and brand, its state can still change.
     * The rule is checked against the state the device has <em>before</em> this call.
     *
     * @return the names of the fields that actually changed
     * @throws DeviceConflictException if the device is in use and name or brand would change
     */
    public List<String> update(String newName, String newBrand, DeviceState newState) {
        // validate everything first so a rejected update never leaves the device half changed
        if (newName != null) {
            requireText(newName, "name");
        }
        if (newBrand != null) {
            requireText(newBrand, "brand");
        }
        boolean nameChanges = newName != null && !newName.equals(name);
        boolean brandChanges = newBrand != null && !newBrand.equals(brand);
        boolean stateChanges = newState != null && newState != state;

        if (state == DeviceState.IN_USE && (nameChanges || brandChanges)) {
            throw new DeviceConflictException("Name and brand cannot be updated while the device is in use");
        }

        List<String> changed = new ArrayList<>();
        if (nameChanges) {
            name = newName;
            changed.add("name");
        }
        if (brandChanges) {
            brand = newBrand;
            changed.add("brand");
        }
        if (stateChanges) {
            state = newState;
            changed.add("state");
        }
        return changed;
    }

    /**
     * @throws DeviceConflictException if the device is in use
     */
    public void assertDeletable() {
        if (state == DeviceState.IN_USE) {
            throw new DeviceConflictException("Devices in use cannot be deleted");
        }
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }

    private static DeviceState requireState(DeviceState value) {
        if (value == null) {
            throw new IllegalArgumentException("state must not be null");
        }
        return value;
    }
}
