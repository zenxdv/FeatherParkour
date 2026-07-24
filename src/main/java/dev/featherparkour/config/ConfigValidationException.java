package dev.featherparkour.config;

/** Indicates that a configuration file could be read but did not pass validation. */
public final class ConfigValidationException extends Exception {
    private static final long serialVersionUID = 1L;

    public ConfigValidationException(final String message) {
        super(message);
    }

    public ConfigValidationException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
