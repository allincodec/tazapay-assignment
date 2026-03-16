package io.allincode.tazapay.consumer;

import io.allincode.tazapay.queue.MessageQueue;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;

@Service
public class ConsumerService {

    private final MessageQueue messageQueue;
    private final List<Thread> listenerThreads = new ArrayList<>();

    public ConsumerService(MessageQueue messageQueue) {
        this.messageQueue = messageQueue;
    }

    @PostConstruct
    public void startListeners() {
        messageQueue.allQueues().forEach((partition, queue) -> {
            Thread t = Thread.ofVirtual()
                    .name("consumer-partition-" + partition)
                    .start(() -> listen(partition, queue));
            listenerThreads.add(t);
        });
    }

    @PreDestroy
    public void stopListeners() {
        listenerThreads.forEach(Thread::interrupt);
    }

    public long activeWorkerCount() {
        return listenerThreads.stream().filter(Thread::isAlive).count();
    }

    private void listen(int partition, BlockingQueue<String> queue) {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                 queue.take();
                 Thread.sleep(Duration.ofMillis(1000));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

}
