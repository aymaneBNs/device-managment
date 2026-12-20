package com.example.deviceapi.exception;

// a domain rule forbids the requested operation
public class DeviceConflictException extends RuntimeException {

    public DeviceConflictException(String message) {
        super(message);
    }
}
