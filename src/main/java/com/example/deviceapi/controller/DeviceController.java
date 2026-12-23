package com.example.deviceapi.controller;

import com.example.deviceapi.config.PaginationProperties;
import com.example.deviceapi.dto.DeviceRequest;
import com.example.deviceapi.dto.DeviceRequestUpdate;
import com.example.deviceapi.dto.DeviceResponse;
import com.example.deviceapi.entity.DeviceState;
import com.example.deviceapi.service.DeviceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/devices")
@RequiredArgsConstructor
@Tag(name = "Devices")
public class DeviceController {

    private final DeviceService service;
    private final PaginationProperties pagination;

    @Operation(summary = "Create a device")
    @ApiResponse(responseCode = "201", description = "Device created")
    @ApiResponse(responseCode = "400",
            description = "Invalid request: blank name or brand, missing or unknown state, or unreadable body")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DeviceResponse create(@Valid @RequestBody DeviceRequest request) {
        return DeviceResponse.createFrom(service.create(request));
    }

    @Operation(summary = "Get a device by id")
    @ApiResponse(responseCode = "200", description = "Device found")
    @ApiResponse(responseCode = "404", description = "Device not found")
    @GetMapping("/{id}")
    public DeviceResponse get(@PathVariable UUID id) {
        return DeviceResponse.createFrom(service.get(id));
    }

    @Operation(summary = "List devices, you can filter by brand and/or state if provided",
            description = "Paged and sorted in descending order. " +
                          "page starts at 0, size can be passed but also configured by default to 10, max 100 , " +
                          "sortBy value can be passed but the default value is by device name.")
    @ApiResponse(responseCode = "200", description = "Page of devices")
    @ApiResponse(responseCode = "400",
            description = "Invalid parameter: negative page, size below 1, unknown state, " +
                          "or sortBy not one of name, brand, state, creationTime")
    @GetMapping
    public Page<DeviceResponse> list(@RequestParam(required = false) String brand,
                                     @RequestParam(required = false) DeviceState state,
                                     @RequestParam(defaultValue = "0") @Min(0) int page,
                                     @RequestParam(required = false) @Min(1) Integer size,
                                     @RequestParam(defaultValue = "name")
                                     @Pattern(regexp = "name|brand|state|creationTime") String sortBy) {
        int pageSize = size == null ? pagination.defaultSize() : Math.min(size, pagination.maxSize());
        Pageable pageable = PageRequest.of(page, pageSize, Sort.by(Sort.Direction.DESC, sortBy));
        return service.list(brand, state, pageable).map(DeviceResponse::createFrom);
    }

    @Operation(summary = "Fully update a device, name, brand and state are all required",
            description = "Replaces the device. Use PATCH to change only some fields.")
    @ApiResponse(responseCode = "200", description = "Device updated")
    @ApiResponse(responseCode = "400",
            description = "Invalid request: a field is missing, blank or too long, or an unknown field was sent")
    @ApiResponse(responseCode = "404", description = "Device not found")
    @ApiResponse(responseCode = "409",
            description = "Device is in use and name/brand would change, or it was modified concurrently (retry)")
    @PutMapping("/{id}")
    public DeviceResponse replace(@PathVariable UUID id, @Valid @RequestBody DeviceRequest request) {
        return DeviceResponse.createFrom(service.replace(id, request));
    }

    @Operation(summary = "Partially update a device, fields that are not sent are left unchanged")
    @ApiResponse(responseCode = "200", description = "Device updated")
    @ApiResponse(responseCode = "400", description = "Invalid request: blank or too long name or brand, unknown field")
    @ApiResponse(responseCode = "404", description = "Device not found")
    @ApiResponse(responseCode = "409",
            description = "Device is in use and name/brand would change, or it was modified concurrently (retry)")
    @PatchMapping("/{id}")
    public DeviceResponse patch(@PathVariable UUID id, @Valid @RequestBody DeviceRequestUpdate request) {
        return DeviceResponse.createFrom(service.patch(id, request));
    }

    @Operation(summary = "Delete a device")
    @ApiResponse(responseCode = "204", description = "Device deleted")
    @ApiResponse(responseCode = "404", description = "Device not found")
    @ApiResponse(responseCode = "409", description = "Device is in use, or it was modified concurrently (retry)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
