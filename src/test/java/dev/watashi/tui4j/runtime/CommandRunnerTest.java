package dev.watashi.tui4j.runtime;

import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.CmdFailedMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.msg.NoopMsg;
import dev.watashi.tui4j.msg.QuitMsg;
import dev.watashi.tui4j.msg.TickMsg;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandRunnerTest {

    private record Tag(String name) implements Msg {
    }

    private static Msg await(final BlockingQueue<Msg> queue) throws InterruptedException {
        final Msg msg = queue.poll(2, TimeUnit.SECONDS);
        assertTrue(msg != null, "timed out waiting for a message");
        return msg;
    }

    @Test
    void ofDeliversReturnedMessage() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(Cmd.of(() -> new Tag("loaded")));
            assertEquals(new Tag("loaded"), await(queue));
        }
    }

    @Test
    void nullResultBecomesNoopMsg() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(Cmd.of(() -> null));
            assertEquals(NoopMsg.INSTANCE, await(queue));
        }
    }

    @Test
    void supplierExceptionBecomesCmdFailedMsg() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final IllegalStateException boom = new IllegalStateException("boom");
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(Cmd.of(() -> {
                throw boom;
            }));
            final CmdFailedMsg failed = assertInstanceOf(CmdFailedMsg.class, await(queue));
            assertSame(boom, failed.error());
        }
    }

    @Test
    void attemptAllowsCheckedExceptions() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(Cmd.attempt(() -> {
                throw new IOException("disk gone");
            }));
            final CmdFailedMsg failed = assertInstanceOf(CmdFailedMsg.class, await(queue));
            assertInstanceOf(IOException.class, failed.error());
            assertEquals("disk gone", failed.error().getMessage());
        }
    }

    @Test
    void runExecutesTaskThenProducesNoop() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final AtomicBoolean ran = new AtomicBoolean();
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(Cmd.run(() -> ran.set(true)));
            assertEquals(NoopMsg.INSTANCE, await(queue));
            assertTrue(ran.get());
        }
    }

    @Test
    void runExceptionBecomesCmdFailedMsg() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(Cmd.run(() -> {
                throw new IllegalArgumentException("bad");
            }));
            final CmdFailedMsg failed = assertInstanceOf(CmdFailedMsg.class, await(queue));
            assertInstanceOf(IllegalArgumentException.class, failed.error());
        }
    }

    @Test
    void batchRunsChildrenConcurrently() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final CountDownLatch bothStarted = new CountDownLatch(2);
        final CountDownLatch release = new CountDownLatch(1);
        final Cmd a = Cmd.attempt(() -> {
            bothStarted.countDown();
            release.await(2, TimeUnit.SECONDS);
            return new Tag("a");
        });
        final Cmd b = Cmd.attempt(() -> {
            bothStarted.countDown();
            release.await(2, TimeUnit.SECONDS);
            return new Tag("b");
        });
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(Cmd.batch(a, b));
            // Both children must have started before either is allowed to finish.
            assertTrue(bothStarted.await(2, TimeUnit.SECONDS), "batch children did not run concurrently");
            release.countDown();
            final Msg first = await(queue);
            final Msg second = await(queue);
            assertEquals(Set.of(new Tag("a"), new Tag("b")), Set.of(first, second));
        }
    }

    @Test
    void batchAndSequenceIgnoreNullAndNoneEntries() {
        assertEquals(Cmd.none(), Cmd.batch((Cmd) null));
        assertEquals(Cmd.none(), Cmd.batch(null, Cmd.none()));
        assertEquals(Cmd.none(), Cmd.sequence((Cmd) null));
        assertEquals(Cmd.none(), Cmd.sequence(Cmd.none()));
        final Cmd only = Cmd.of(() -> new Tag("only"));
        assertSame(only, Cmd.batch(Cmd.none(), only, null));
        assertSame(only, Cmd.sequence(null, only, Cmd.none()));
    }

    @Test
    void batchHandlesNestedBatchesAndLists() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(Cmd.batch(List.of(
                    Cmd.batch(Cmd.of(() -> new Tag("a")), Cmd.of(() -> new Tag("b"))),
                    Cmd.sequence(Cmd.of(() -> new Tag("c")), Cmd.of(() -> new Tag("d"))))));
            final List<Msg> seen = List.of(await(queue), await(queue), await(queue), await(queue));
            assertEquals(4, Set.copyOf(seen).size());
            assertTrue(seen.containsAll(List.of(new Tag("a"), new Tag("b"), new Tag("c"), new Tag("d"))));
        }
    }

    @Test
    void sequenceRunsChildrenInOrder() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final AtomicBoolean ran = new AtomicBoolean();
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(Cmd.sequence(
                    Cmd.of(() -> new Tag("a")),
                    Cmd.of(() -> new Tag("b")),
                    Cmd.run(() -> ran.set(true)),
                    Cmd.of(() -> new Tag("c"))));
            assertEquals(new Tag("a"), await(queue));
            assertEquals(new Tag("b"), await(queue));
            assertEquals(NoopMsg.INSTANCE, await(queue));
            assertTrue(ran.get());
            assertEquals(new Tag("c"), await(queue));
        }
    }

    @Test
    void sequenceWaitsForPreviousChildBeforeStartingNext() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final CountDownLatch started = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(Cmd.sequence(
                    Cmd.attempt(() -> {
                        started.countDown();
                        release.await(2, TimeUnit.SECONDS);
                        return new Tag("first");
                    }),
                    Cmd.of(() -> new Tag("second"))));
            assertTrue(started.await(2, TimeUnit.SECONDS));
            assertNull(queue.poll(100, TimeUnit.MILLISECONDS), "second child started before first finished");
            release.countDown();
            assertEquals(new Tag("first"), await(queue));
            assertEquals(new Tag("second"), await(queue));
        }
    }

    @Test
    void sequenceTreatsFailureAsCompletion() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(Cmd.sequence(
                    Cmd.of(() -> {
                        throw new IllegalStateException("fail");
                    }),
                    Cmd.of(() -> new Tag("after"))));
            assertInstanceOf(CmdFailedMsg.class, await(queue));
            assertEquals(new Tag("after"), await(queue));
        }
    }

    @Test
    void quitStopsSequence() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final AtomicBoolean ran = new AtomicBoolean();
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(Cmd.sequence(Cmd.quit(), Cmd.run(() -> ran.set(true))));
            assertEquals(QuitMsg.INSTANCE, await(queue));
            assertFalse(ran.get());
            assertNull(queue.poll(50, TimeUnit.MILLISECONDS));
        }
    }

    @Test
    void nestedSequenceStopsOnQuit() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final AtomicBoolean afterInner = new AtomicBoolean();
        final AtomicBoolean afterOuter = new AtomicBoolean();
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(Cmd.sequence(
                    Cmd.of(() -> new Tag("first")),
                    Cmd.sequence(Cmd.quit(), Cmd.run(() -> afterInner.set(true))),
                    Cmd.run(() -> afterOuter.set(true))));
            assertEquals(new Tag("first"), await(queue));
            assertEquals(QuitMsg.INSTANCE, await(queue));
            assertFalse(afterInner.get());
            assertFalse(afterOuter.get());
            assertNull(queue.poll(50, TimeUnit.MILLISECONDS));
        }
    }

    @Test
    void batchDoesNotWaitForQuitToStartOtherChildren() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final CountDownLatch ran = new CountDownLatch(1);
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(Cmd.batch(Cmd.quit(), Cmd.run(ran::countDown)));
            assertTrue(ran.await(2, TimeUnit.SECONDS));
            assertEquals(QuitMsg.INSTANCE, await(queue));
        }
    }

    @Test
    void tickFiresOnSchedulerAdvance() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final ManualScheduler scheduler = new ManualScheduler();
        try (CommandRunner runner = new CommandRunner(scheduler, queue::offer)) {
            runner.dispatch(Cmd.tick(Duration.ofMillis(100), "spinner"));
            assertEquals(1, scheduler.pendingCount());
            assertEquals(0, scheduler.advance(Duration.ofMillis(99)));
            assertNull(queue.poll(20, TimeUnit.MILLISECONDS));
            assertEquals(1, scheduler.advance(Duration.ofMillis(1)));
            assertEquals(new TickMsg("spinner"), await(queue));
            assertEquals(0, scheduler.pendingCount());
        }
    }

    @Test
    void tickBeforeACommandInSequenceDelaysTheNextCommand() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final ManualScheduler scheduler = new ManualScheduler();
        try (CommandRunner runner = new CommandRunner(scheduler, queue::offer)) {
            runner.dispatch(Cmd.sequence(
                    Cmd.tick(Duration.ofMillis(50), "wait"),
                    Cmd.of(() -> new Tag("after"))));
            scheduler.advance(Duration.ofMillis(49));
            assertNull(queue.poll(20, TimeUnit.MILLISECONDS));
            scheduler.advance(Duration.ofMillis(1));
            assertEquals(new TickMsg("wait"), await(queue));
            assertEquals(new Tag("after"), await(queue));
        }
    }

    @Test
    void tickSupplierCanReturnAnyMessageOrFail() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final ManualScheduler scheduler = new ManualScheduler();
        try (CommandRunner runner = new CommandRunner(scheduler, queue::offer)) {
            runner.dispatch(Cmd.tick(Duration.ofMillis(5), () -> null));
            scheduler.advance(Duration.ofMillis(5));
            assertEquals(NoopMsg.INSTANCE, await(queue));

            runner.dispatch(Cmd.tick(Duration.ofMillis(5), () -> {
                throw new IllegalStateException("tick failed");
            }));
            scheduler.advance(Duration.ofMillis(5));
            assertInstanceOf(CmdFailedMsg.class, await(queue));

            runner.dispatch(Cmd.tick(Duration.ofMillis(5), () -> new Tag("custom")));
            scheduler.advance(Duration.ofMillis(5));
            assertEquals(new Tag("custom"), await(queue));
        }
    }

    @Test
    void sequenceContinuesAfterTickFailure() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final ManualScheduler scheduler = new ManualScheduler();
        try (CommandRunner runner = new CommandRunner(scheduler, queue::offer)) {
            runner.dispatch(Cmd.sequence(
                    Cmd.tick(Duration.ofMillis(5), () -> {
                        throw new IllegalStateException("tick failed");
                    }),
                    Cmd.of(() -> new Tag("after"))));
            scheduler.advance(Duration.ofMillis(5));
            assertInstanceOf(CmdFailedMsg.class, await(queue));
            assertEquals(new Tag("after"), await(queue));
        }
    }

    @Test
    void closeCancelsPendingTicks() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final ManualScheduler scheduler = new ManualScheduler();
        final CommandRunner runner = new CommandRunner(scheduler, queue::offer);
        runner.dispatch(Cmd.tick(Duration.ofMillis(100), "spinner"));
        assertEquals(1, scheduler.pendingCount());
        runner.close();
        assertEquals(0, scheduler.advance(Duration.ofSeconds(1)));
        assertNull(queue.poll(30, TimeUnit.MILLISECONDS));
    }

    @Test
    void closeInterruptsBlockingCommandsAndSuppressesLateResults() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final CountDownLatch started = new CountDownLatch(1);
        final CountDownLatch interrupted = new CountDownLatch(1);
        final CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer);
        runner.dispatch(Cmd.attempt(() -> {
            started.countDown();
            try {
                new CountDownLatch(1).await();
            } catch (final InterruptedException e) {
                interrupted.countDown();
                throw e;
            }
            return new Tag("never");
        }));
        assertTrue(started.await(2, TimeUnit.SECONDS));
        runner.close();
        assertTrue(interrupted.await(2, TimeUnit.SECONDS), "worker was not interrupted");
        assertNull(queue.poll(50, TimeUnit.MILLISECONDS), "late result was delivered after close");
        runner.close();
    }

    @Test
    void dispatchAfterCloseDoesNothing() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer);
        runner.close();
        runner.dispatch(Cmd.of(() -> new Tag("late")));
        runner.dispatch(Cmd.quit());
        assertNull(queue.poll(50, TimeUnit.MILLISECONDS));
    }

    @Test
    void nullAndNoneAreIgnored() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            runner.dispatch(null);
            runner.dispatch(Cmd.none());
            assertNull(queue.poll(30, TimeUnit.MILLISECONDS));
        }
    }

    @Test
    void tickThatFiresImmediatelyIsNotLeftPending() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        final AtomicBoolean cancelled = new AtomicBoolean();
        final Scheduler inline = (delay, task) -> {
            task.run();
            return () -> cancelled.set(true);
        };
        final CommandRunner runner = new CommandRunner(inline, queue::offer);
        runner.dispatch(Cmd.tick(Duration.ZERO, "now"));
        assertEquals(new TickMsg("now"), await(queue));
        runner.close();
        assertFalse(cancelled.get(), "a tick that already fired must not stay registered");
    }

    @Test
    void quitDeliversQuitMessage() throws Exception {
        final BlockingQueue<Msg> queue = new LinkedBlockingQueue<>();
        try (CommandRunner runner = new CommandRunner(new ManualScheduler(), queue::offer)) {
            final AtomicReference<Throwable> unexpected = new AtomicReference<>();
            try {
                runner.dispatch(Cmd.quit());
            } catch (final Throwable t) {
                unexpected.set(t);
            }
            assertNull(unexpected.get());
            assertEquals(QuitMsg.INSTANCE, await(queue));
        }
    }
}
