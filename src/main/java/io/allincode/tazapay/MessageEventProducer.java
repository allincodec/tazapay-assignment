package io.allincode.tazapay;

import io.allincode.tazapay.consumer.ConsumerService;
import io.allincode.tazapay.queue.MessageQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.concurrent.BlockingQueue;

@Component
public class MessageEventProducer {

    private static final Logger log = LoggerFactory.getLogger(MessageEventProducer.class);

    private final MessageQueue messageQueue;

    public MessageEventProducer(MessageQueue messageQueue) {
        this.messageQueue = messageQueue;
    }

    public int partitionFor(int id) {
        return messageQueue.partitionFor(id);
    }

    public BlockingQueue<String> queueForPartition(int partition) {
        return messageQueue.get(partition);
    }

    // Blocks the caller if queue is full (backpressure), resumes when space is available
    public void produce(IncomingEvent incomingEvent, BlockingQueue<String> queue) throws InterruptedException {
        queue.put(incomingEvent.toString());
    }

    public int messageInFlight(BlockingQueue<String> queue) {
        return queue.size();
    }

}
