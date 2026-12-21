package com.tattle.live;

import com.tattle.config.TattleProperties;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter.SseEventBuilder;

/** Keeps track of open dashboards and sends each one the same events. */
@Component
public class LiveFeed {

    private static final long NEVER_TIME_OUT = 0;

    private final List<SseEmitter> viewers = new CopyOnWriteArrayList<>();
    private final int maxViewers;

    LiveFeed(TattleProperties properties) {
        this.maxViewers = properties.live().maxViewers();
    }

    public SseEmitter open() {
        // Every viewer costs memory on a small server, so there is a limit
        if (viewers.size() >= maxViewers) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Too many people are watching right now");
        }
        SseEmitter viewer = new SseEmitter(NEVER_TIME_OUT);
        viewer.onCompletion(() -> viewers.remove(viewer));
        viewer.onError(error -> viewers.remove(viewer));
        viewers.add(viewer);
        // Sending something straight away tells the browser the connection is open
        send(viewer, SseEmitter.event().comment("connected"));
        return viewer;
    }

    public boolean hasViewers() {
        return !viewers.isEmpty();
    }

    public void broadcast(String eventName, Object body) {
        for (SseEmitter viewer : viewers) {
            send(viewer, SseEmitter.event().name(eventName).data(body, MediaType.APPLICATION_JSON));
        }
    }

    /**
     * Stops proxies closing a quiet connection. It is also the only way to notice a closed tab,
     * because a dropped connection stays invisible until something is written to it.
     */
    @Scheduled(fixedDelayString = "${tattle.live.heartbeat}")
    void heartbeat() {
        for (SseEmitter viewer : viewers) {
            send(viewer, SseEmitter.event().comment("still here"));
        }
    }

    private void send(SseEmitter viewer, SseEventBuilder event) {
        try {
            viewer.send(event);
        } catch (IOException | IllegalStateException closed) {
            viewers.remove(viewer);
        }
    }
}
