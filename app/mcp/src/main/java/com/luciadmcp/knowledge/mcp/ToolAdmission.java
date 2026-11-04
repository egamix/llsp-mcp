package com.luciadmcp.knowledge.mcp;

import java.time.Duration;
import java.util.ArrayDeque;

/** Shared bounded FIFO admission. Execution budgets start only after acquire succeeds. */
final class ToolAdmission implements AutoCloseable {
    enum Outcome { ADMITTED, WORK_LIMIT, CANCELLED }
    private final int capacity, queueCapacity;
    private final long waitNanos;
    private final ArrayDeque<Object> waiters=new ArrayDeque<>();
    private int active;
    private boolean closed;
    ToolAdmission() { this(4,2,Duration.ofSeconds(2)); }
    ToolAdmission(int capacity,int queueCapacity,Duration timeout) {
        if(capacity<1 || queueCapacity<0 || timeout.isNegative())throw new IllegalArgumentException();
        this.capacity=capacity;this.queueCapacity=queueCapacity;this.waitNanos=timeout.toNanos();
    }
    synchronized Outcome acquire() {
        if(closed || Thread.currentThread().isInterrupted())return Outcome.CANCELLED;
        if(active<capacity && waiters.isEmpty()) { active++;return Outcome.ADMITTED; }
        if(waiters.size()>=queueCapacity)return Outcome.WORK_LIMIT;
        Object ticket=new Object();waiters.addLast(ticket);
        long started=System.nanoTime();
        try {
            while(true) {
                if(closed || Thread.currentThread().isInterrupted())return Outcome.CANCELLED;
                long remaining=waitNanos-(System.nanoTime()-started);
                if(remaining<=0)return Outcome.WORK_LIMIT;
                if(waiters.peekFirst()==ticket && active<capacity) {
                    waiters.removeFirst();active++;return Outcome.ADMITTED;
                }
                try { java.util.concurrent.TimeUnit.NANOSECONDS.timedWait(this,remaining); }
                catch(InterruptedException e) { Thread.currentThread().interrupt();return Outcome.CANCELLED; }
            }
        } finally { waiters.remove(ticket);notifyAll(); }
    }
    synchronized void release() {
        if(active==0)throw new IllegalStateException("No admission to release");
        active--;notifyAll();
    }
    synchronized int waiting() { return waiters.size(); }
    @Override public synchronized void close() { closed=true;notifyAll(); }
}
