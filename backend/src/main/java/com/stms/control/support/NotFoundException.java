package com.stms.control.support;

/** A requested object does not exist (HTTP 404). */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String what, Object id) {
        super(what + " " + id + " was not found.");
    }

    public static NotFoundException of(String what, Object id) {
        return new NotFoundException(what, id);
    }
}
