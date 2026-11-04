package com.luciadmcp.knowledge.mcp;
import org.junit.jupiter.api.Test;
import java.time.Duration;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
class ToolAdmissionTest {
    static void queued(ToolAdmission admission,int count) throws Exception {
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
        while(admission.waiting()!=count && System.nanoTime()<end)Thread.onSpinWait();
        assertEquals(count,admission.waiting());
    }
    @Test void fourExecuteTwoWaitInFifoOrderAndSeventhRejects() throws Exception {
        var admission=new ToolAdmission();
        for(int i=0;i<4;i++)assertEquals(ToolAdmission.Outcome.ADMITTED,admission.acquire());
        try(var executor=Executors.newVirtualThreadPerTaskExecutor()) {
            var first=executor.submit(admission::acquire);queued(admission,1);
            var second=executor.submit(admission::acquire);queued(admission,2);
            assertEquals(ToolAdmission.Outcome.WORK_LIMIT,admission.acquire());
            admission.release();assertEquals(ToolAdmission.Outcome.ADMITTED,first.get(1,TimeUnit.SECONDS));assertFalse(second.isDone());
            admission.release();assertEquals(ToolAdmission.Outcome.ADMITTED,second.get(1,TimeUnit.SECONDS));
            for(int i=0;i<4;i++)admission.release();
            assertEquals(ToolAdmission.Outcome.ADMITTED,admission.acquire());admission.release();
        }
    }
    @Test void expiryRemovesReservationAndNeverAdmits() throws Exception {
        var admission=new ToolAdmission(1,2,Duration.ofMillis(60));admission.acquire();
        try(var executor=Executors.newVirtualThreadPerTaskExecutor()) {
            long start=System.nanoTime();var expired=executor.submit(admission::acquire);
            assertEquals(ToolAdmission.Outcome.WORK_LIMIT,expired.get(1,TimeUnit.SECONDS));
            assertTrue(System.nanoTime()-start<TimeUnit.SECONDS.toNanos(1));assertEquals(0,admission.waiting());
            admission.release();assertEquals(ToolAdmission.Outcome.ADMITTED,admission.acquire());admission.release();
        }
    }
    @Test void interruptAndCloseUnblockWithoutLeakingAndPreserveInterrupt() throws Exception {
        var admission=new ToolAdmission();for(int i=0;i<4;i++)admission.acquire();
        var result=new CompletableFuture<Boolean>();
        Thread thread=Thread.ofVirtual().start(()->result.complete(admission.acquire()==ToolAdmission.Outcome.CANCELLED && Thread.currentThread().isInterrupted()));
        queued(admission,1);thread.interrupt();assertTrue(result.get(1,TimeUnit.SECONDS));queued(admission,0);
        try(var executor=Executors.newVirtualThreadPerTaskExecutor()) {
            var closed=executor.submit(admission::acquire);queued(admission,1);admission.close();
            assertEquals(ToolAdmission.Outcome.CANCELLED,closed.get(1,TimeUnit.SECONDS));
            assertEquals(ToolAdmission.Outcome.CANCELLED,admission.acquire());
            for(int i=0;i<4;i++)admission.release();
        }
    }
    @Test void toolDefaultsAreSpecific() {
        for(String name:ReadTools.NAMES)assertEquals(name.equals("search_knowledge") || name.equals("check_symbols")?5000:1000,ReadTools.defaultExecutionMillis(name));
    }
}
