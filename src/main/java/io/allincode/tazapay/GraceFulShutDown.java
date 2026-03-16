package io.allincode.tazapay;

import io.allincode.tazapay.consumer.ConsumerService;
import io.allincode.tazapay.queue.MessageQueue;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

import java.util.Random;
import java.util.Scanner;
import java.util.concurrent.BlockingQueue;

@Component
public class GraceFulShutDown implements CommandLineRunner {

    private static final int POLL_MS = 10;

    private final IncomingRequestWriter incomingRequestWriter;
    private final MessageQueue messageQueue;
    private final ConsumerService consumerService;
    private final ConfigurableApplicationContext context;

    public GraceFulShutDown(IncomingRequestWriter incomingRequestWriter,
                            MessageQueue messageQueue,
                            ConsumerService consumerService,
                            ConfigurableApplicationContext context) {
        this.incomingRequestWriter = incomingRequestWriter;
        this.messageQueue = messageQueue;
        this.consumerService = consumerService;
        this.context = context;
    }

    @Override
    public void run(String... args) {
        Scanner scanner = new Scanner(System.in);
        while (true) {
            printMenu();
            if (!scanner.hasNextLine()) break;
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) continue;
            String[] parts = line.split("\\s+");
            switch (parts[0].toLowerCase()) {
                case "1" -> addEventInteractive(scanner);
                case "2" -> addRandomEvents();
                case "3" -> printMetrics();
                case "4" -> { initiateShutdown(); return; }
                default  -> System.out.println("  Invalid option, try again.");
            }
        }
    }

    private void printMenu() {
        System.out.println();
        System.out.println("==============================");
        System.out.println("       Tazapay Queue CLI      ");
        System.out.println("==============================");
        System.out.println("  1. Add event");
        System.out.println("  2. Add 50 random events");
        System.out.println("  3. Metrics");
        System.out.println("  4. Shutdown");
        System.out.println("==============================");
        System.out.print("Select: ");
    }

    private void addRandomEvents() {
        Thread.ofVirtual().name("random-event-producer").start(() -> {
            Random random = new Random();
            int queued = 0;
            for (int i = 1; i <= 50; i++) {
                int id = random.nextInt(100) + 1;
                String name = "ankit" + i;
                try {
                    incomingRequestWriter.writeToQueue(new IncomingEvent(id, name));
                    queued++;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            System.out.println("  " + queued + " random events queued.");
        });
    }

    private void addEventInteractive(Scanner scanner) {
        System.out.print("  Enter id   : ");
        String idInput = scanner.hasNextLine() ? scanner.nextLine().trim() : "";
        System.out.print("  Enter name : ");
        String name = scanner.hasNextLine() ? scanner.nextLine().trim() : "";
        try {
            int id = Integer.parseInt(idInput);
            incomingRequestWriter.writeToQueue(new IncomingEvent(id, name));
            System.out.println("  Event queued -> id=" + id + " name=" + name);
        } catch (NumberFormatException e) {
            System.out.println("  Invalid id, must be a number.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void printMetrics() {
        System.out.println("=== Metrics ===");
        System.out.println("Inbox queue depth  : " + incomingRequestWriter.getQueueDepth());
        System.out.println("Active workers     : " + consumerService.activeWorkerCount());
        System.out.println("Dropped requests   : " + incomingRequestWriter.getDroppedCount());
        messageQueue.allQueues().forEach((partition, queue) ->
                System.out.println("Partition " + partition + " depth: " + queue.size()));
        System.out.println("===============");
    }

    private static final int GRACE_PERIOD_SECONDS = 30;

    private void initiateShutdown() {
        System.out.println("  Shutting down — grace period " + GRACE_PERIOD_SECONDS + "s...");
        incomingRequestWriter.stopIntake();

        long deadline = System.currentTimeMillis() + (GRACE_PERIOD_SECONDS * 1000L);
        for (BlockingQueue<String> queue : messageQueue.allQueues().values()) {
            while (!queue.isEmpty()) {
                if (System.currentTimeMillis() >= deadline) {
                    System.out.println("  Grace period expired, " + queue.size() + " events dropped.");
                    incomingRequestWriter.stopRouter();
                    context.close();
                    return;
                }
                System.out.println("  Waiting for queue to drain, size: " + queue.size());
                try {
                    Thread.sleep(POLL_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        System.out.println("  All queues drained. Goodbye.");
        incomingRequestWriter.stopRouter();
        context.close();
    }
}