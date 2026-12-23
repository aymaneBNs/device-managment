package com.example.deviceapi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.deviceapi.dto.DeviceRequest;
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
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class DeviceServiceTest {

    @Mock
    private DeviceRepository repository;

    @InjectMocks
    private DeviceService service;

    @Test
    void patchChangesAllFieldsAndKeepsCreationTime() {
        Device device = storedDevice(DeviceState.AVAILABLE);
        Instant createdAt = device.getCreationTime();

        Device updated = service.patch(device.getId(),
                new DeviceRequestUpdate("Pixel 9", "Alphabet", DeviceState.INACTIVE));

        assertThat(updated.getName()).isEqualTo("Pixel 9");
        assertThat(updated.getBrand()).isEqualTo("Alphabet");
        assertThat(updated.getState()).isEqualTo(DeviceState.INACTIVE);
        assertThat(updated.getCreationTime()).isEqualTo(createdAt);
    }

    @Test
    void updateOnlyChangesTheFieldsThatAreSent() {
        Device device = storedDevice(DeviceState.AVAILABLE);

        Device updated = service.patch(device.getId(), new DeviceRequestUpdate("Pixel 9", null, null));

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

        assertThatThrownBy(() -> service.patch(id, new DeviceRequestUpdate("Pixel", null, null)))
                .isInstanceOf(DeviceNotFoundException.class);
    }

    @Test
    void updateCannotUpdateNameWhenDeviceIsInUse() {
        Device device = storedDevice(DeviceState.IN_USE);

        assertThatThrownBy(() -> service.patch(device.getId(), new DeviceRequestUpdate("Other", null, null)))
                .isInstanceOf(DeviceConflictException.class);
    }

    @Test
    void updateCannotUpdateBrandWhenDeviceIsInUse() {
        Device device = storedDevice(DeviceState.IN_USE);

        assertThatThrownBy(() -> service.patch(device.getId(), new DeviceRequestUpdate(null, "Samsung", null)))
                .isInstanceOf(DeviceConflictException.class);
    }

    @Test
    void updateAllowsChangingTheStateOfDeviceInUse() {
        Device device = storedDevice(DeviceState.IN_USE);

        Device updated = service.patch(device.getId(), new DeviceRequestUpdate(null, null, DeviceState.AVAILABLE));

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

    @Test
    void replaceOverwritesEveryField() {
        Device device = storedDevice(DeviceState.AVAILABLE);

        Device replaced = service.replace(device.getId(), new DeviceRequest("Pixel 9", "Alphabet", DeviceState.INACTIVE));

        assertThat(replaced.getName()).isEqualTo("Pixel 9");
        assertThat(replaced.getBrand()).isEqualTo("Alphabet");
        assertThat(replaced.getState()).isEqualTo(DeviceState.INACTIVE);
    }

    @Test
    void replaceCannotChangeNameOrBrandWhenDeviceIsInUse() {
        Device device = storedDevice(DeviceState.IN_USE);

        assertThatThrownBy(() -> service.replace(device.getId(), new DeviceRequest("Other", "Google", DeviceState.IN_USE)))
                .isInstanceOf(DeviceConflictException.class);
    }

    @Test
    void replaceAllowsChangingOnlyTheStateOfADeviceInUse() {
        Device device = storedDevice(DeviceState.IN_USE);

        Device replaced = service.replace(device.getId(), new DeviceRequest("Pixel", "Google", DeviceState.AVAILABLE));

        assertThat(replaced.getState()).isEqualTo(DeviceState.AVAILABLE);
    }

    @Test
    void replaceThrowsWhenDeviceDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.replace(id, new DeviceRequest("Pixel", "Google", DeviceState.AVAILABLE)))
                .isInstanceOf(DeviceNotFoundException.class);
    }

    private Device storedDevice(DeviceState state) {
        Device device = Device.create("Pixel", "Google", state);
        ReflectionTestUtils.setField(device, "id", UUID.randomUUID());
        when(repository.findById(device.getId())).thenReturn(Optional.of(device));
        return device;
    }
}
