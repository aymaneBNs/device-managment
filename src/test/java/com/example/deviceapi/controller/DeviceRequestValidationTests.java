package com.example.deviceapi.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.deviceapi.entity.Device;
import com.example.deviceapi.entity.DeviceState;
import com.example.deviceapi.repository.DeviceRepository;
import com.example.deviceapi.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** What a client sees when it sends something wrong: always a 4xx problem detail that says what to fix. */
@IntegrationTest
class DeviceRequestValidationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DeviceRepository repository;

    @BeforeEach
    void cleanRepo() {
        repository.deleteAll();
    }

    @Test
    void createListsEveryInvalidFieldInTheProblemDetail() throws Exception {
        mockMvc.perform(post("/api/v1/devices").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": " "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors[*].field", hasItems("name", "brand", "state")));
    }

    @Test
    void createRejectsANameLongerThanTheColumn() throws Exception {
        mockMvc.perform(post("/api/v1/devices").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"" + "x".repeat(256) + "\", \"brand\": \"Google\", \"state\": \"AVAILABLE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItems("name")));
    }

    @Test
    void createRejectsAnUnknownState() throws Exception {
        mockMvc.perform(post("/api/v1/devices").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Pixel", "brand": "Google", "state": "BROKEN"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createRejectsAnUnknownField() throws Exception {
        mockMvc.perform(post("/api/v1/devices").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Pixel", "brand": "Google", "state": "AVAILABLE", "colour": "red"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createRejectsMalformedJson() throws Exception {
        mockMvc.perform(post("/api/v1/devices").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createRejectsAnUnsupportedContentType() throws Exception {
        mockMvc.perform(post("/api/v1/devices").contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void aTypoInAPatchIsAnErrorNotASilentNoOp() throws Exception {
        Device device = repository.save(Device.create("Pixel", "Google", DeviceState.AVAILABLE));

        mockMvc.perform(patch("/api/v1/devices/{id}", device.getId())
                        
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"nmae": "Pixel 9"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void patchRejectsABlankName() throws Exception {
        Device device = repository.save(Device.create("Pixel", "Google", DeviceState.AVAILABLE));

        mockMvc.perform(patch("/api/v1/devices/{id}", device.getId())
                        
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name": "   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItems("name")));
    }

    @Test
    void putRequiresEveryField() throws Exception {
        Device device = repository.save(Device.create("Pixel", "Google", DeviceState.AVAILABLE));

        mockMvc.perform(put("/api/v1/devices/{id}", device.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Pixel 9"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItems("brand", "state")));
        assertThat(repository.findById(device.getId()).orElseThrow().getName()).isEqualTo("Pixel");
    }

    @Test
    void putRejectsABlankNameAndAnUnknownField() throws Exception {
        Device device = repository.save(Device.create("Pixel", "Google", DeviceState.AVAILABLE));

        mockMvc.perform(put("/api/v1/devices/{id}", device.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": " ", "brand": "Google", "state": "AVAILABLE"}
                                """))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/devices/{id}", device.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Pixel", "brand": "Google", "state": "AVAILABLE", "colour": "red"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getRejectsAMalformedId() throws Exception {
        mockMvc.perform(get("/api/v1/devices/{id}", "not-a-uuid")).andExpect(status().isBadRequest());
    }

    @Test
    void notFoundIsAProblemDetailWithTheId() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(get("/api/v1/devices/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(containsString(id.toString())));
    }

    @Test
    void conflictIsAProblemDetail() throws Exception {
        Device device = repository.save(Device.create("Pixel", "Google", DeviceState.IN_USE));

        mockMvc.perform(patch("/api/v1/devices/{id}", device.getId())
                        
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name": "Other"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "abc"})
    void listRejectsAnInvalidPage(String page) throws Exception {
        mockMvc.perform(get("/api/v1/devices").param("page", page)).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-5", "abc"})
    void listRejectsAnInvalidSize(String size) throws Exception {
        mockMvc.perform(get("/api/v1/devices").param("size", size)).andExpect(status().isBadRequest());
    }

    @Test
    void listNamesTheInvalidParameter() throws Exception {
        mockMvc.perform(get("/api/v1/devices").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItems("page")));
    }

    @Test
    void listRejectsAnUnknownState() throws Exception {
        mockMvc.perform(get("/api/v1/devices").param("state", "BROKEN")).andExpect(status().isBadRequest());
    }

    @Test
    void errorsNeverLeakInternals() throws Exception {
        mockMvc.perform(get("/api/v1/devices").param("sortBy", "password"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString("Exception"))))
                .andExpect(content().string(not(containsString("org.springframework"))));
    }
}
