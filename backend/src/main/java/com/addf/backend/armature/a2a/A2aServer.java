package com.addf.backend.armature.a2a;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import io.a2a.server.events.InMemoryQueueManager;
import io.a2a.server.requesthandlers.DefaultRequestHandler;
import io.a2a.server.requesthandlers.RequestHandler;
import io.a2a.server.tasks.InMemoryPushNotificationConfigStore;
import io.a2a.server.tasks.InMemoryTaskStore;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

/**
 * The A2A SDK's protocol machinery, configured once (SPEC-INC-08, decision 2): its request handler, which turns
 * {@code message/send} into task events and waits for the result; an in memory task store and event queues; push
 * notifications off, as the agent card says; and a bounded pool for the executor.
 *
 * <p>The handler is held here rather than declared as a bean: the SDK annotates it for CDI ({@code @Inject},
 * {@code @PostConstruct}), and Spring would act on those annotations. Built with the SDK's own factory, it waits up to
 * five seconds for a task to finish before answering with the task as it stands.
 */
@Component
class A2aServer {

    private final ThreadPoolExecutor pool;
    private final RequestHandler handler;

    A2aServer(ArmatureAgentExecutor executor) {
        AtomicInteger threads = new AtomicInteger();
        this.pool = new ThreadPoolExecutor(2, 8, 60, TimeUnit.SECONDS, new ArrayBlockingQueue<>(100), task -> {
            Thread thread = new Thread(task, "a2a-agent-" + threads.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
        InMemoryTaskStore tasks = new InMemoryTaskStore();
        this.handler = DefaultRequestHandler.create(executor, tasks, new InMemoryQueueManager(tasks),
                new InMemoryPushNotificationConfigStore(), task -> {
                }, pool);
    }

    RequestHandler handler() {
        return handler;
    }

    @PreDestroy
    void stop() {
        pool.shutdown();
    }
}
