package com.github.appreciated.vortex_forge.performance;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Remembers the errors in the log, because a page can look fine to the browser although it failed on the server.
 */
class LoggedErrors extends AppenderBase<ILoggingEvent> {

    private final Set<String> messages = new LinkedHashSet<>();

    LoggedErrors() {
        Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        setContext(root.getLoggerContext());
        start();
        root.addAppender(this);
    }

    @Override
    protected synchronized void append(ILoggingEvent event) {
        if (event.getLevel().isGreaterOrEqual(Level.ERROR)) {
            messages.add(event.getFormattedMessage().lines().findFirst().orElse(""));
        }
    }

    synchronized Set<String> takeAll() {
        Set<String> taken = new LinkedHashSet<>(messages);
        messages.clear();
        return taken;
    }
}
