package com.example.deviceapi.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

import com.example.deviceapi.entity.Device;
import com.example.deviceapi.entity.DeviceState;
import com.example.deviceapi.repository.DeviceRepository;
import com.example.deviceapi.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Real threads against the real PostgreSQL: the only way to show that two writers cannot both win.
 * Every writer is released at the same instant.
 */
@IntegrationTest
class DeviceConcurrencyTests {

    private static final int WRITERS = 8;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DeviceRepository repository;

    @BeforeEach
    void cleanRepo() {
        repository.deleteAll();
    }

    @Test
    void theSecondWriterOfAStaleEntityGetsAnOptimisticLockFailure() {
        Device saved = repository.save(Device.create("Pixel", "Google", DeviceState.AVAILABLE));
        // two users load the same row, each in its own transaction
        Device first = repository.findById(saved.getId()).orElseThrow();
        Device second = repository.findById(saved.getId()).orElseThrow();
        first.update("First", null, null);
        second.update("Second", null, null);

        repository.saveAndFlush(first);

        assertThatThrownBy(() -> repository.saveAndFlush(second))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        Device stored = repository.findById(saved.getId()).orElseThrow();
        assertThat(stored.getName()).isEqualTo("First");
        assertThat(stored.getVersion()).isEqualTo(1);
    }

    @RepeatedTest(5)
    void concurrentPatchesNeverLoseAnUpdate() throws Exception {
        Device device = repository.save(Device.create("Pixel", "Google", DeviceState.AVAILABLE));
        List<Callable<Integer>> writers = new ArrayList<>();
        for (int i = 0; i < WRITERS; i++) {
            String body = "{\"name\": \"Writer " + i + "\"}";
            writers.add(() -> mockMvc.perform(patch("/api/v1/devices/{id}", device.getId())
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = raceAll(writers);

        // A writer either succeeds or is told to retry (409), nothing else, and every success is really stored:
        // the version counts the committed updates, so an update that was acknowledged cannot have been overwritten.
        long successes = statuses.stream().filter(s -> s == 200).count();
        assertThat(statuses).allMatch(s -> s == 200 || s == 409);
        assertThat(successes).isGreaterThanOrEqualTo(1);
        assertThat(repository.findById(device.getId()).orElseThrow().getVersion()).isEqualTo(successes);
    }

    @RepeatedTest(10)
    void aDeviceCannotBeDeletedAndMarkedInUseAtTheSameTime() throws Exception {
        Device device = repository.save(Device.create("Pixel", "Google", DeviceState.AVAILABLE));
        Callable<Integer> deleter = () -> mockMvc.perform(delete("/api/v1/devices/{id}", device.getId()))
                .andReturn().getResponse().getStatus();
        Callable<Integer> userStartingARental = () -> mockMvc.perform(patch("/api/v1/devices/{id}", device.getId())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"state\": \"IN_USE\"}"))
                .andReturn().getResponse().getStatus();

        List<Integer> statuses = raceAll(List.of(deleter, userStartingARental));

        // Both started from "AVAILABLE": at most one may win. Without the version check both would, and a device
        // would be deleted while someone was renting it.
        assertThat(statuses).filteredOn(s -> s == 204 || s == 200).hasSize(1);
        if (statuses.get(0) == 204) {
            assertThat(repository.existsById(device.getId())).isFalse();
        } else {
            assertThat(repository.findById(device.getId()).orElseThrow().getState()).isEqualTo(DeviceState.IN_USE);
        }
    }

    /** Runs all tasks at once (after a shared start signal) and returns their results in submission order. */
    private static <T> List<T> raceAll(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        try {
            CountDownLatch ready = new CountDownLatch(tasks.size());
            CountDownLatch go = new CountDownLatch(1);
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return task.call();
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
