package com.example.deviceapi.repository;

import com.example.deviceapi.entity.Device;
import com.example.deviceapi.entity.DeviceState;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceRepository extends JpaRepository<Device, UUID> {

    Page<Device> findByBrand(String brand, Pageable pageable);

    Page<Device> findByState(DeviceState state, Pageable pageable);

    Page<Device> findByBrandAndState(String brand, DeviceState state, Pageable pageable);
}
