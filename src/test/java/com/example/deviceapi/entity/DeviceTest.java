package com.example.deviceapi.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.deviceapi.exception.DeviceConflictException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** The business rules hold without Spring, a database or the service: that is the point of keeping them here. */
class DeviceTest {

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n"})
    @DisplayName("a device cannot be created with a blank name or brand")
    void create_blankText_isRejected(String blank) {
        assertThatThrownBy(() -> Device.create(blank, "Google", DeviceState.AVAILABLE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("name");
        assertThatThrownBy(() -> Device.create("Pixel", blank, DeviceState.AVAILABLE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("brand");
    }

    @Test
    void create_withoutState_isRejected() {
        assertThatThrownBy(() -> Device.create("Pixel", "Google", null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("state");
    }

    @Test
    void create_setsCreationTimeAndStartsAtVersionZero() {
        Device device = Device.create("Pixel", "Google", DeviceState.AVAILABLE);

        assertThat(device.getCreationTime()).isNotNull();
        assertThat(device.getVersion()).isZero();
    }

    @Test
    void update_inUseDevice_cannotChangeNameOrBrand() {
        Device device = Device.create("Pixel", "Google", DeviceState.IN_USE);

        assertThatThrownBy(() -> device.update("Other", null, null)).isInstanceOf(DeviceConflictException.class);
        assertThatThrownBy(() -> device.update(null, "Samsung", null)).isInstanceOf(DeviceConflictException.class);
        assertThat(device.getName()).isEqualTo("Pixel");
        assertThat(device.getBrand()).isEqualTo("Google");
    }

    @Test
    @DisplayName("the in-use rule looks at the state before the update, so state + name together is still rejected")
    void update_inUseDevice_cannotChangeNameEvenWhenLeavingInUseInTheSameCall() {
        Device device = Device.create("Pixel", "Google", DeviceState.IN_USE);

        assertThatThrownBy(() -> device.update("Other", null, DeviceState.AVAILABLE))
                .isInstanceOf(DeviceConflictException.class);
        assertThat(device.getState()).isEqualTo(DeviceState.IN_USE);
    }

    @Test
    void update_inUseDevice_sendingTheSameNameIsNotAChange() {
        Device device = Device.create("Pixel", "Google", DeviceState.IN_USE);

        assertThatCode(() -> device.update("Pixel", "Google", DeviceState.INACTIVE)).doesNotThrowAnyException();
        assertThat(device.getState()).isEqualTo(DeviceState.INACTIVE);
    }

    @Test
    void update_reportsOnlyTheFieldsThatChanged() {
        Device device = Device.create("Pixel", "Google", DeviceState.AVAILABLE);

        assertThat(device.update("Pixel 9", "Google", DeviceState.INACTIVE)).containsExactly("name", "state");
    }

    @Test
    void update_blankName_isRejectedAndLeavesTheDeviceUntouched() {
        Device device = Device.create("Pixel", "Google", DeviceState.AVAILABLE);

        assertThatThrownBy(() -> device.update("Valid", "  ", DeviceState.INACTIVE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(device.getName()).isEqualTo("Pixel");
        assertThat(device.getState()).isEqualTo(DeviceState.AVAILABLE);
    }

    @Test
    void assertDeletable_inUse_throws() {
        assertThatThrownBy(() -> Device.create("Pixel", "Google", DeviceState.IN_USE).assertDeletable())
                .isInstanceOf(DeviceConflictException.class);
        assertThatCode(() -> Device.create("Pixel", "Google", DeviceState.INACTIVE).assertDeletable())
                .doesNotThrowAnyException();
    }
}
