package com.example.deviceapi.service;

import com.example.deviceapi.dto.DeviceRequest;
import com.example.deviceapi.dto.DeviceRequestUpdate;
import com.example.deviceapi.entity.Device;
import com.example.deviceapi.entity.DeviceState;
import com.example.deviceapi.exception.DeviceConflictException;
import com.example.deviceapi.exception.DeviceNotFoundException;
import com.example.deviceapi.repository.DeviceRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DeviceService {

    private final DeviceRepository repository;

    @Transactional
    public Device create(DeviceRequest request) {
        return repository.save(Device.builder()
                .name(request.name())
                .brand(request.brand())
                .state(request.state())
                .creationTime(Instant.now())  // no timeZone requirement it will use the server time zone
                .build());
    }

    public Device get(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new DeviceNotFoundException("Device " + id + " not found"));
    }

    @Transactional(readOnly = true)
    public Page<Device> list(String brand, DeviceState state, Pageable pageable) {
        if (brand != null && state != null) {
            return repository.findByBrandAndState(brand, state, pageable);
        }
        if (brand != null) {
            return repository.findByBrand(brand, pageable);
        }
        if (state != null) {
            return repository.findByState(state, pageable);
        }
        return repository.findAll(pageable);
    }

    @Transactional
    public Device update(UUID id, DeviceRequestUpdate request) {
        Device device = get(id);
        boolean nameChanges = request.name() != null && !request.name().equals(device.getName());
        boolean brandChanges = request.brand() != null && !request.brand().equals(device.getBrand());
        if (device.getState() == DeviceState.IN_USE && (nameChanges || brandChanges)) {
            throw new DeviceConflictException("Name and brand cannot be updated while the device is in use");
        }

        if (request.name() != null) {
            device.setName(request.name());
        }
        if (request.brand() != null) {
            device.setBrand(request.brand());
        }
        if (request.state() != null) {
            device.setState(request.state());
        }
        return device;
    }

    @Transactional
    public void delete(UUID id) {
        Device device = get(id);
        if (device.getState() == DeviceState.IN_USE) {
            throw new DeviceConflictException("Devices in use cannot be deleted");
        }
        repository.delete(device);
    }
}
