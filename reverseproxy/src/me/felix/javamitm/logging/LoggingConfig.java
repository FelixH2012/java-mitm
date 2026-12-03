package me.felix.javamitm.logging;

import java.util.logging.ConsoleHandler;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Central logging configuration for the {@code me.felix.javamitm} namespace.
 */
public final class LoggingConfig {

    private static final String BASE_LOGGER_NAME = "me.felix.javamitm";
    private static final String LOG_FORMAT = "[%1$tF %1$tT] [%4$-7s] [%3$s] %5$s%6$s%n";

    private LoggingConfig() {
    }

    public static void configure(final Level level) {
        System.setProperty("java.util.logging.SimpleFormatter.format", LOG_FORMAT);

        final Logger rootLogger = Logger.getLogger(BASE_LOGGER_NAME);
        rootLogger.setUseParentHandlers(false);
        rootLogger.setLevel(level);

        for (final Handler existing : rootLogger.getHandlers()) {
            rootLogger.removeHandler(existing);
        }

        rootLogger.addHandler(createConsoleHandler(level, new SimpleFormatter()));
    }

    private static Handler createConsoleHandler(final Level level, final Formatter formatter) {
        final ConsoleHandler handler = new ConsoleHandler();
        handler.setLevel(level);
        handler.setFormatter(formatter);
        return handler;
    }
}
