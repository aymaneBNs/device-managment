package com.example.deviceapi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.deviceapi.dto.DeviceRequestUpdate;
import com.example.deviceapi.entity.Device;
import com.example.deviceapi.entity.DeviceState;
import com.example.deviceapi.exception.DeviceConflictException;
import com.example.deviceapi.exception.DeviceNotFoundException;
import com.example.deviceapi.repository.DeviceRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DeviceServiceTest {

    @Mock
    private DeviceRepository repository;

    @InjectMocks
    private DeviceService service;

    @Test
    void updateChangesAllFieldsAndKeepsCreationTime() {
        Device device = storedDevice(DeviceState.AVAILABLE);
        Instant createdAt = device.getCreationTime();

        Device updated = service.update(device.getId(),
                new DeviceRequestUpdate("Pixel 9", "Alphabet", DeviceState.INACTIVE));

        assertThat(updated.getName()).isEqualTo("Pixel 9");
        assertThat(updated.getBrand()).isEqualTo("Alphabet");
        assertThat(updated.getState()).isEqualTo(DeviceState.INACTIVE);
        assertThat(updated.getCreationTime()).isEqualTo(createdAt);
    }

    @Test
    void updateOnlyChangesTheFieldsThatAreSent() {
        Device device = storedDevice(DeviceState.AVAILABLE);

        Device updated = service.update(device.getId(), new DeviceRequestUpdate("Pixel 9", null, null));

        assertThat(updated.getName()).isEqualTo("Pixel 9");
        assertThat(updated.getBrand()).isEqualTo("Google");
        assertThat(updated.getState()).isEqualTo(DeviceState.AVAILABLE);
    }

    @Test
    void getThrowsWhenDeviceDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id)).isInstanceOf(DeviceNotFoundException.class);
    }

    @Test
    void updateThrowsWhenDeviceDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(id, new DeviceRequestUpdate("Pixel", null, null)))
                .isInstanceOf(DeviceNotFoundException.class);
    }

    @Test
    void updateCannotUpdateNameWhenDeviceIsInUse() {
        Device device = storedDevice(DeviceState.IN_USE);

        assertThatThrownBy(() -> service.update(device.getId(), new DeviceRequestUpdate("Other", null, null)))
                .isInstanceOf(DeviceConflictException.class);
    }

    @Test
    void updateCannotUpdateBrandWhenDeviceIsInUse() {
        Device device = storedDevice(DeviceState.IN_USE);

        assertThatThrownBy(() -> service.update(device.getId(), new DeviceRequestUpdate(null, "Samsung", null)))
                .isInstanceOf(DeviceConflictException.class);
    }

    @Test
    void updateAllowsChangingTheStateOfDeviceInUse() {
        Device device = storedDevice(DeviceState.IN_USE);

        Device updated = service.update(device.getId(), new DeviceRequestUpdate(null, null, DeviceState.AVAILABLE));

        assertThat(updated.getState()).isEqualTo(DeviceState.AVAILABLE);
    }

    @Test
    void deleteRemovesDeviceThatIsNotInUse() {
        Device device = storedDevice(DeviceState.INACTIVE);

        service.delete(device.getId());

        verify(repository).delete(device);
    }
    @Test
    void deleteRejectsDeviceInUse() {
        Device device = storedDevice(DeviceState.IN_USE);

        assertThatThrownBy(() -> service.delete(device.getId()))
                .isInstanceOf(DeviceConflictException.class);
        verify(repository, never()).delete(any());
    }

    @Test
    void deleteThrowsWhenDeviceDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(id)).isInstanceOf(DeviceNotFoundException.class);
        verify(repository, never()).delete(any());
    }

    private Device storedDevice(DeviceState state) {
        Device device = Device.builder()
                .id(UUID.randomUUID())
                .name("Pixel")
                .brand("Google")
                .state(state)
                .creationTime(Instant.parse("2026-01-01T10:00:00Z"))
                .build();
        when(repository.findById(device.getId())).thenReturn(Optional.of(device));
        return device;
    }
}
