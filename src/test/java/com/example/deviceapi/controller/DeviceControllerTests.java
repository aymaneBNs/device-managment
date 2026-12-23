package com.example.deviceapi.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.deviceapi.entity.Device;
import com.example.deviceapi.entity.DeviceState;
import com.example.deviceapi.repository.DeviceRepository;
import com.example.deviceapi.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class DeviceControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DeviceRepository repository;

    @BeforeEach
    void cleanRepo() {
        repository.deleteAll();
    }

    // Creation Tests
    @Test
    void createReturns201WithDeviceDetails() throws Exception {
        mockMvc.perform(post("/api/v1/devices").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Pixel", "brand": "Google", "state": "AVAILABLE"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.brand").value("Google"))
                .andExpect(jsonPath("$.creationTime").isNotEmpty());
    }

    @Test
    void createShouldReturnProperErrorOnMissingBrandParam() throws Exception {
        mockMvc.perform(post("/api/v1/devices").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": " ", "state": "BROKEN"}
                                """))
                .andExpect(status().isBadRequest());
    }

    // Get Tests
    @Test
    void getReturnsDevice() throws Exception {
        Device device = save("Pixel", "Google", DeviceState.AVAILABLE);

        mockMvc.perform(get("/api/v1/devices/{id}", device.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Pixel"));
    }

    @Test
    void getReturns404ForUnknownDevice() throws Exception {
        mockMvc.perform(get("/api/v1/devices/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    // Fetch Tests
    @Test
    void listIsPaginatedByDefault() throws Exception {
        for (int i = 0; i < 25; i++) {
            save("Device " + i, "Acme", DeviceState.AVAILABLE);
        }

        mockMvc.perform(get("/api/v1/devices"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(10)))
                .andExpect(jsonPath("$.page.totalElements").value(25));
    }

    @Test
    void listReturnsTheRequestedPageWhenPassed() throws Exception {
        for (int i = 0; i < 25; i++) {
            save("Device " + i, "Acme", DeviceState.AVAILABLE);
        }

        mockMvc.perform(get("/api/v1/devices").param("page", "2").param("size", "10"))
                .andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.page.number").value(2));
    }

    @Test
    void listIsSortedByDefault() throws Exception {
        save("Alpha", "Acme", DeviceState.AVAILABLE);
        save("Charlie", "Acme", DeviceState.AVAILABLE);
        save("Bravo", "Acme", DeviceState.AVAILABLE);

        mockMvc.perform(get("/api/v1/devices"))
                .andExpect(jsonPath("$.content[0].name").value("Charlie"))
                .andExpect(jsonPath("$.content[2].name").value("Alpha"));
    }

    @Test
    void listReturnsTheRequestedPageWhenSortingPassed() throws Exception {
        save("Alpha", "Acme", DeviceState.AVAILABLE);
        save("Bravo", "Zeta", DeviceState.AVAILABLE);

        mockMvc.perform(get("/api/v1/devices").param("sortBy", "brand"))
                .andExpect(jsonPath("$.content[0].brand").value("Zeta"));
    }

    @Test
    void listRejectsInvalidSortField() throws Exception {
        mockMvc.perform(get("/api/v1/devices").param("sortBy", "password")).andExpect(status().isBadRequest());
    }

    @Test
    void listFiltersByBrandWorks() throws Exception {
        save("Pixel", "Google", DeviceState.AVAILABLE);
        save("Galaxy", "Samsung", DeviceState.AVAILABLE);

        mockMvc.perform(get("/api/v1/devices").param("brand", "Google"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].name").value("Pixel"));
    }

    @Test
    void listFiltersByStateWorks() throws Exception {
        save("Pixel", "Google", DeviceState.AVAILABLE);
        save("Galaxy", "Samsung", DeviceState.IN_USE);

        mockMvc.perform(get("/api/v1/devices").param("state", "IN_USE"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].name").value("Galaxy"));
    }


    // Update Tests
    @Test
    void putNeverChangesCreationTime() throws Exception {
        Device device = save("Pixel", "Google", DeviceState.AVAILABLE);

        mockMvc.perform(put("/api/v1/devices/{id}", device.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Pixel 9", "brand": "Google", "state": "AVAILABLE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Pixel 9"))
                .andExpect(jsonPath("$.creationTime").value(device.getCreationTime().toString()));
    }

    @Test
    void patchKeepsOtherFieldsIntact() throws Exception {
        Device device = save("Pixel", "Google", DeviceState.AVAILABLE);

        mockMvc.perform(patch("/api/v1/devices/{id}", device.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"state": "INACTIVE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("INACTIVE"))
                .andExpect(jsonPath("$.name").value("Pixel"))
                .andExpect(jsonPath("$.brand").value("Google"));
    }



    @Test
    void putReturns404ForUnknownDevice() throws Exception {
        mockMvc.perform(put("/api/v1/devices/{id}", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Pixel", "brand": "Google", "state": "AVAILABLE"}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void patchCannotChangeNameOfDeviceInUse() throws Exception {
        Device device = save("Pixel", "Google", DeviceState.IN_USE);

        mockMvc.perform(patch("/api/v1/devices/{id}", device.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Other"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void patchReturns404ForUnknownDevice() throws Exception {
        mockMvc.perform(patch("/api/v1/devices/{id}", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Pixel"}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void putReplacesEveryField() throws Exception {
        Device device = save("Pixel", "Google", DeviceState.AVAILABLE);

        mockMvc.perform(put("/api/v1/devices/{id}", device.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Galaxy", "brand": "Samsung", "state": "INACTIVE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Galaxy"))
                .andExpect(jsonPath("$.brand").value("Samsung"))
                .andExpect(jsonPath("$.state").value("INACTIVE"))
                .andExpect(jsonPath("$.id").value(device.getId().toString()));
    }

    @Test
    void putIsIdempotent() throws Exception {
        Device device = save("Pixel", "Google", DeviceState.AVAILABLE);
        String body = """
                {"name": "Galaxy", "brand": "Samsung", "state": "INACTIVE"}
                """;

        mockMvc.perform(put("/api/v1/devices/{id}", device.getId()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/devices/{id}", device.getId()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Galaxy"));
    }

    @Test
    void putCannotChangeNameOfDeviceInUse() throws Exception {
        Device device = save("Pixel", "Google", DeviceState.IN_USE);

        mockMvc.perform(put("/api/v1/devices/{id}", device.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Other", "brand": "Google", "state": "IN_USE"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void putCanReleaseADeviceInUse() throws Exception {
        Device device = save("Pixel", "Google", DeviceState.IN_USE);

        mockMvc.perform(put("/api/v1/devices/{id}", device.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Pixel", "brand": "Google", "state": "AVAILABLE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("AVAILABLE"));
    }

    // Delete Tests
    @Test
    void deleteRemovesDevice() throws Exception {
        Device device = save("Pixel", "Google", DeviceState.AVAILABLE);

        mockMvc.perform(delete("/api/v1/devices/{id}", device.getId()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/devices/{id}", device.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteReturns404ForUnknownDevice() throws Exception {
        mockMvc.perform(delete("/api/v1/devices/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteRejectsDeviceInUse() throws Exception {
        Device device = save("Pixel", "Google", DeviceState.IN_USE);

        mockMvc.perform(delete("/api/v1/devices/{id}", device.getId()))
                .andExpect(status().isConflict());
    }

    private Device save(String name, String brand, DeviceState state) {
        return repository.save(Device.create(name, brand, state));
    }
}
