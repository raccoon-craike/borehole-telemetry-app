package ru.raccoon.exception;

public class BoreholeNotFoundException extends RuntimeException {
    public BoreholeNotFoundException(String message) {
        super(message);
    }
}