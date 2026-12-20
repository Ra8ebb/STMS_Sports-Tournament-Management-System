package com.stms.model;

/**
 * Thrown by an entity when a business rule is violated (for example "registration is closed",
 * "the venue is already booked"). The control layer translates it into HTTP 409/422 with the
 * message shown to the user, so messages must be written for end users.
 */
public class DomainException extends RuntimeException {

    /** Kind of rule that failed; decides the HTTP status. */
    public enum Kind {
        /** Input values are invalid (HTTP 422). */
        INVALID,
        /** The request conflicts with the current state of the data (HTTP 409). */
        CONFLICT
    }

    private final Kind kind;

    public DomainException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public static DomainException invalid(String message) {
        return new DomainException(Kind.INVALID, message);
    }

    public static DomainException conflict(String message) {
        return new DomainException(Kind.CONFLICT, message);
    }

    public Kind getKind() {
        return kind;
    }
}
