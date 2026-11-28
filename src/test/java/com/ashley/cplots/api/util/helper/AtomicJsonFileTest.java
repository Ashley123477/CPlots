package com.ashley.cplots.api.util.helper;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;

class AtomicJsonFileTest {
    @TempDir Path directory;
    Path target() { return directory.resolve("RegionTeams.json"); }
    void seed() throws IOException { Files.writeString(target(),"{\"owner\":\"original\"}"); }
    void clean() throws IOException { try(var files=Files.list(directory)) { assertEquals(List.of(target()),files.toList()); } }
    static void move(Path a,Path b,boolean atomic) throws IOException { Files.move(a,b,StandardCopyOption.REPLACE_EXISTING); }
    @Test void retryDeniedAtomicReplacementWithoutDeletingPreviousData() throws Exception {
        seed(); var calls=new AtomicInteger(); var pauses=new AtomicInteger();
        AtomicJsonFile.write(target(),w->w.write("{\"owner\":\"new\"}"),(a,b,atomic)->{
            assertTrue(atomic); assertEquals("{\"owner\":\"original\"}",Files.readString(b));
            if(calls.getAndIncrement()<3)throw new AccessDeniedException(a.toString(),b.toString(),null);
            move(a,b,atomic);
        },ms->pauses.incrementAndGet());
        assertEquals(4,calls.get()); assertEquals(3,pauses.get()); assertEquals("new",JsonParser.parseString(Files.readString(target())).getAsJsonObject().get("owner").getAsString());clean();
    }
    @Test void persistentDenialIsBoundedAndPreservesOldFile() throws Exception {
        seed();var calls=new AtomicInteger();
        assertThrows(AccessDeniedException.class,()->AtomicJsonFile.write(target(),w->w.write("new"),(a,b,atomic)->{calls.incrementAndGet();throw new AccessDeniedException(a.toString());},ms->{}));
        assertEquals(21,calls.get());assertTrue(Files.readString(target()).contains("original"));clean();
    }
    @Test void unsupportedAtomicMoveUsesExplicitFallbackAndRetriesItsDenial() throws Exception {
        seed();var calls=new AtomicInteger();
        AtomicJsonFile.write(target(),w->w.write("{}"),(a,b,atomic)->{
            int n=calls.incrementAndGet();if(n==1){assertTrue(atomic);throw new AtomicMoveNotSupportedException(a.toString(),b.toString(),"test provider");}
            assertFalse(atomic);if(n==2)throw new AccessDeniedException(a.toString());move(a,b,atomic);
        },ms->{});assertEquals(3,calls.get());clean();
    }
    @Test void serializationFailureDoesNotReplacePreviousTeamData() throws Exception {
        seed();assertThrows(IOException.class,()->AtomicJsonFile.write(target(),w->{w.write("partial");throw new IOException("injected writer failure");}));assertTrue(Files.readString(target()).contains("original"));clean();
    }
    @Test void unrelatedMoveErrorsAreNotRetried() throws Exception {
        seed();var calls=new AtomicInteger();assertThrows(NoSuchFileException.class,()->AtomicJsonFile.write(target(),w->w.write("{}"),(a,b,atomic)->{calls.incrementAndGet();throw new NoSuchFileException(a.toString());},ms->fail("Unexpected retry")));assertEquals(1,calls.get());clean();
    }
    @Test void interruptionPreservesOldDataAndInterruptStatus() throws Exception {
        seed();try {
            assertThrows(InterruptedIOException.class,()->AtomicJsonFile.write(target(),w->w.write("{}"),(a,b,atomic)->{throw new AccessDeniedException(a.toString());},ms->{throw new InterruptedException("shutdown");}));
            assertTrue(Thread.currentThread().isInterrupted());assertTrue(Files.readString(target()).contains("original"));clean();
        } finally {Thread.interrupted();}
    }
    @Test void concurrentWritersHaveDistinctTempsAndNeverOverlapForSameFile() throws Exception {
        seed();var active=new AtomicInteger();var names=ConcurrentHashMap.<Path>newKeySet();var pool=Executors.newFixedThreadPool(4);var tasks=new ArrayList<Future<?>>();
        try {
            for(int thread=0;thread<4;thread++) {int id=thread;tasks.add(pool.submit(()->{
                for(int n=0;n<150;n++) {int value=n;try {
                    AtomicJsonFile.write(target(),w->{assertEquals(1,active.incrementAndGet());try {w.write("{\"writer\":"+id+",\"sequence\":"+value+",\"members\":[\"owner\",\"member\"]}");}finally {active.decrementAndGet();}},(a,b,atomic)->{names.add(a);move(a,b,atomic);},ms->{});
                } catch(IOException error){throw new UncheckedIOException(error);}}
            }));}
            for(var task:tasks)task.get(30,TimeUnit.SECONDS);
            assertEquals(600,names.size());assertEquals(2,JsonParser.parseString(Files.readString(target())).getAsJsonObject().getAsJsonArray("members").size());clean();
        } finally {pool.shutdownNow();assertTrue(pool.awaitTermination(10,TimeUnit.SECONDS));}
    }
}
