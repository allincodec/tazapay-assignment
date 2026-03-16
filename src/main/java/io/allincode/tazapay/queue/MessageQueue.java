package io.allincode.tazapay.queue;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Component
public class MessageQueue {

    private static final int NUMBER_OF_QUEUES = 3;

    // partition number → queue
    private final Map<Integer, BlockingQueue<String>> queues;

    public MessageQueue(@Value("${QUEUE_MAX_CAPACITY:50}") int capacity) {
        queues = IntStream.range(0, NUMBER_OF_QUEUES)
                .boxed()
                .collect(Collectors.toMap(i -> i, i -> new LinkedBlockingQueue<>(capacity)));
    }

    public BlockingQueue<String> get(int partition) {
        return queues.get(partition);
    }

    public int partitionFor(int id) {
        return id % NUMBER_OF_QUEUES;
    }

    public Map<Integer, BlockingQueue<String>> allQueues() {
        return queues;
    }

}
