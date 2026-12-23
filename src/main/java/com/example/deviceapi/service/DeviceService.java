package com.example.deviceapi.service;

import com.example.deviceapi.dto.DeviceRequest;
import com.example.deviceapi.dto.DeviceRequestUpdate;
import com.example.deviceapi.entity.Device;
import com.example.deviceapi.entity.DeviceState;
import com.example.deviceapi.exception.DeviceConflictException;
import com.example.deviceapi.exception.DeviceNotFoundException;
import com.example.deviceapi.repository.DeviceRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceService {

    private final DeviceRepository repository;

    @Transactional
    public Device create(DeviceRequest request) {
        Device device = repository.save(Device.create(request.name(), request.brand(), request.state()));
        log.info("Device created: id={}, state={}", device.getId(), device.getState());
        return device;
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

    /** Full update (PUT): every field is replaced by the value in the request. */
    @Transactional
    public Device replace(UUID id, DeviceRequest request) {
        return apply(id, request.name(), request.brand(), request.state());
    }

    /** Partial update (PATCH): fields that are null are left unchanged. */
    @Transactional
    public Device patch(UUID id, DeviceRequestUpdate request) {
        return apply(id, request.name(), request.brand(), request.state());
    }

    /**
     * Two requests that change the same device at the same time cannot both succeed: the @Version column makes
     * the loser fail at commit with an optimistic lock failure (reported as 409), so no update is silently lost.
     */
    private Device apply(UUID id, String name, String brand, DeviceState state) {
        Device device = get(id);
        List<String> changed;
        try {
            changed = device.update(name, brand, state);
        } catch (DeviceConflictException ex) {
            log.warn("Update rejected: device {} is in use, name and brand cannot be changed", id);
            throw ex;
        }
        log.info("Device updated: id={}, changed fields={}", id, changed);
        return device;
    }

    @Transactional
    public void delete(UUID id) {
        Device device = get(id);
        try {
            device.assertDeletable();
        } catch (DeviceConflictException ex) {
            log.warn("Delete rejected: device {} is in use", id);
            throw ex;
        }
        repository.delete(device);
        log.info("Device deleted: id={}", id);
    }
}
