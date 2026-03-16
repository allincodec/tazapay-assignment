package io.allincode.tazapay;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class IncomingRequestWriter {

    private final MessageEventProducer messageEventProducer;
    private static final int INBOX_CAPACITY = 50;
    private static final int BACKPRESSURE_POLL_MS = 10;

    private final BlockingQueue<IncomingEvent> inbox = new LinkedBlockingQueue<>(INBOX_CAPACITY);
    private volatile Thread routerThread;
    private volatile boolean acceptingEvents = true;
    private final AtomicLong droppedCount = new AtomicLong(0);


    public IncomingRequestWriter(MessageEventProducer messageEventProducer) {
        this.messageEventProducer = messageEventProducer;
    }

    @PostConstruct
    public void startRouter() {

        routerThread = Thread.ofVirtual().name("event-router").start(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    IncomingEvent event = inbox.take();
                    int partition = messageEventProducer.partitionFor(event.getId());
                    BlockingQueue<String> queue = messageEventProducer.queueForPartition(partition);
                    messageEventProducer.produce(event, queue);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });
    }

    @PreDestroy
    public void stopRouter() {
        if (routerThread != null) {
            routerThread.interrupt();
        }
    }

    public void writeToQueue(IncomingEvent incomingEvent) throws InterruptedException {
        if (!acceptingEvents) {
            droppedCount.incrementAndGet();
            return;
        }
        while (!inbox.offer(incomingEvent)) {
            Thread.sleep(BACKPRESSURE_POLL_MS);
        }
    }

    public void stopIntake() {
        acceptingEvents = false;
    }

    public boolean isInboxEmpty() {
        return inbox.isEmpty();
    }

    public int getQueueDepth() {
        return inbox.size();
    }

    public long getDroppedCount() {
        return droppedCount.get();
    }
}
