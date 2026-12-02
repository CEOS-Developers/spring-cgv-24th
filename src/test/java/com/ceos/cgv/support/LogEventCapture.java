package com.ceos.cgv.support;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;
import org.slf4j.event.KeyValuePair;

import java.util.ArrayList;
import java.util.List;

/** 로그 출력 형식과 무관하게 구조화 로그의 key-value를 검증하기 위해 특정 로거의 이벤트를 수집한다. */
public final class LogEventCapture implements AutoCloseable {
    private final Logger logger;
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    private LogEventCapture(Class<?> source) {
        logger = (Logger) LoggerFactory.getLogger(source);
        appender.start();
        logger.addAppender(appender);
    }

    public static LogEventCapture of(Class<?> source) {
        return new LogEventCapture(source);
    }

    /** event key-value가 일치하는 로그 이벤트만 돌려준다. 비동기 스레드가 동시에 기록할 수 있다. */
    public List<ILoggingEvent> eventsNamed(String event) {
        List<ILoggingEvent> snapshot;
        synchronized (appender) {
            snapshot = new ArrayList<>(appender.list);
        }
        return snapshot.stream().filter(entry -> event.equals(keyValue(entry, "event"))).toList();
    }

    public static Object keyValue(ILoggingEvent entry, String key) {
        List<KeyValuePair> pairs = entry.getKeyValuePairs();
        if (pairs == null) {
            return null;
        }
        return pairs.stream().filter(pair -> key.equals(pair.key)).map(pair -> pair.value).findFirst().orElse(null);
    }

    @Override
    public void close() {
        logger.detachAppender(appender);
        appender.stop();
    }
}
