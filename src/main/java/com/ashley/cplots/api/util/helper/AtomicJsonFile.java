package com.ashley.cplots.api.util.helper;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.concurrent.locks.ReentrantLock;

/** Synchronous replacement: readers see the old file until the complete new file is ready. */
final class AtomicJsonFile {
    private static final ReentrantLock[] LOCKS = new ReentrantLock[64];
    static { for (int i = 0; i < LOCKS.length; i++) LOCKS[i] = new ReentrantLock(); }
    private static final int RETRIES = 20;
    private static final long RETRY_MILLIS = 25;
    @FunctionalInterface interface Contents { void write(Writer writer) throws IOException; }
    @FunctionalInterface interface Move { void move(Path source, Path target, boolean atomic) throws IOException; }
    @FunctionalInterface interface Pause { void pause(long millis) throws InterruptedException; }
    private AtomicJsonFile() {}

    static void write(Path path, Contents contents) throws IOException {
        write(path, contents, (source, target, atomic) -> {
            if (atomic) Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            else Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }, Thread::sleep);
    }

    static void write(Path path, Contents contents, Move move, Pause pause) throws IOException {
        Path target = path.toAbsolutePath().normalize();
        ReentrantLock lock = LOCKS[(target.hashCode() & Integer.MAX_VALUE) % LOCKS.length];
        lock.lock();
        Path temporary = null;
        Throwable failure = null;
        try {
            Files.createDirectories(target.getParent());
            temporary = Files.createTempFile(target.getParent(), target.getFileName() + ".", ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) { contents.write(writer); }
            boolean atomic = true;
            int denied = 0;
            while (true) {
                try { move.move(temporary, target, atomic); temporary=null; break; }
                catch (AtomicMoveNotSupportedException unsupported) {
                    if (!atomic) throw unsupported;
                    atomic = false;
                } catch (AccessDeniedException blocked) {
                    if (denied++ >= RETRIES) throw blocked;
                    try { pause.pause(RETRY_MILLIS); }
                    catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        var error = new java.io.InterruptedIOException("Interrupted replacing " + target);
                        error.initCause(interrupted); error.addSuppressed(blocked); throw error;
                    }
                }
            }
        } catch (IOException | RuntimeException | Error error) {
            failure = error; throw error;
        } finally {
            try {
                if (temporary != null) Files.deleteIfExists(temporary);
            } catch (IOException cleanup) {
                if (failure != null) failure.addSuppressed(cleanup); else throw cleanup;
            } finally { lock.unlock(); }
        }
    }
}
