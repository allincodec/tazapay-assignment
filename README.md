# Tazapay Queue

An in-memory partitioned event queue with backpressure, graceful shutdown, and a CLI interface.

## Running

```bash
docker build -t tazapay .
docker run -it tazapay
```

## CLI Menu

```
==============================
       Tazapay Queue CLI
==============================
  1. Add event
  2. Add 50 random eventsa
  3. Metrics
  4. Shutdown
==============================
Select:
```

---

## Add 50 event Multiple times

```
==============================
       Tazapay Queue CLI      
==============================
1. Add event
2. Add 50 random events
3. Metrics
4. Shutdown
   ==============================
   Select:   50 random events queued.
   3
```

## Metrics

Select **3** from the menu to see a live snapshot:

```
=== Metrics ===
Inbox queue depth  : 12        <- events waiting to be routed
Active workers     : 3         <- consumer threads alive (one per partition)
Dropped requests   : 0         <- events rejected after shutdown initiated
Partition 0 depth  : 4         <- events waiting in partition 0
Partition 1 depth  : 5         <- events waiting in partition 1
Partition 2 depth  : 3         <- events waiting in partition 2
===============
```

- **Inbox queue depth** — events sitting in the router inbox, not yet routed to a partition
- **Partition depth** — events routed but not yet consumed; routing is `id % 3`
- **Dropped requests** — incremented only after shutdown is initiated and intake is stopped

---

## Backpressure

Each partition queue has a max capacity of **50 events** (configurable via `QUEUE_MAX_CAPACITY` env var).

When a partition queue is full:
1. The router thread blocks on `queue.put()` — stops pulling from the inbox
2. The inbox fills up (also capped at 50)
3. `writeToQueue()` retries every 10ms until space is available — the producer is naturally slowed

```
Producer → inbox (cap 50) → router thread → partition queue (cap 50) → consumer
                ↑                                       |
           blocks here                          blocks here when full
```

To observe backpressure:
1. Select **2** (add 50 random events) repeatedly
2. Select **3** (metrics) — watch inbox and partition depths climb
3. Depths will stop growing once queues are full — producer pauses automatically

---

## Graceful Shutdown

Select **4** from the menu.

```
  Shutting down — grace period 30s...
  Waiting for queue to drain, size: 18
  Waiting for queue to drain, size: 11
  Waiting for queue to drain, size: 4
  All queues drained. Goodbye.
```

Shutdown sequence:
1. **Intake stopped** — `writeToQueue()` immediately drops new events and increments dropped count
2. **Grace period (30s)** — consumers keep running, draining remaining events from partition queues
3. **Clean exit** — if all queues drain within 30s, router and consumers are stopped cleanly
4. **Forced exit** — if grace period expires, remaining events are dropped and the app exits

```
SIGTERM / select 4
  └─ stopIntake()              no new events accepted
  └─ wait up to 30s            consumers drain partition queues
       └─ drained in time  →   "All queues drained. Goodbye."
       └─ timeout reached  →   "Grace period expired, N events dropped."
  └─ stopRouter()
  └─ context.close()           @PreDestroy stops all consumer threads
```
