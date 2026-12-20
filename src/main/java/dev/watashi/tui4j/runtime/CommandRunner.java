package dev.watashi.tui4j.runtime;

import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.CmdFailedMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.msg.NoopMsg;
import dev.watashi.tui4j.msg.QuitMsg;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Executes {@link Cmd} trees on worker threads and timers, delivering
 * produced messages to a sink.
 *
 * <p>Leaf commands ({@code of}, {@code attempt}, {@code run}) execute on
 * a cached pool of daemon worker threads, ticks on the injected
 * {@link Scheduler}, and composite
 * commands coordinate their children. Failures are converted to
 * {@link CmdFailedMsg}; no exception escapes into the UI loop. Closing the
 * runner cancels pending ticks, interrupts workers and suppresses late
 * messages.
 */
public final class CommandRunner implements AutoCloseable {

    private final Scheduler scheduler;
    private final Consumer<Msg> sink;
    private final ExecutorService workers;
    private final Set<Cancellable> pendingTicks = ConcurrentHashMap.newKeySet();
    private volatile boolean closed;

    /**
     * Creates a runner.
     *
     * @param scheduler timer source for ticks
     * @param sink      destination for produced messages
     */
    public CommandRunner(final Scheduler scheduler, final Consumer<Msg> sink) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.sink = Objects.requireNonNull(sink, "sink");
        this.workers = Executors.newCachedThreadPool(task -> {
            final Thread thread = new Thread(task, "tui4j-worker");
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * Starts executing {@code cmd} without blocking the caller.
     *
     * <p>{@code null} and no-op commands are ignored.
     *
     * @param cmd command to run
     */
    public void dispatch(final Cmd cmd) {
        if (cmd == null || cmd instanceof Cmd.None || closed) {
            return;
        }
        execute(cmd);
    }

    /**
     * Cancels pending ticks, interrupts workers and drops late results.
     * Idempotent.
     */
    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        for (final Cancellable tick : pendingTicks) {
            tick.cancel();
        }
        pendingTicks.clear();
        workers.shutdownNow();
    }

    private CompletableFuture<Boolean> execute(final Cmd cmd) {
        if (closed || cmd == null || cmd instanceof Cmd.None) {
            return CompletableFuture.completedFuture(false);
        }
        try {
            if (cmd instanceof Cmd.Fn fn) {
                return submitLeaf(() -> fn.fn().get());
            }
            if (cmd instanceof Cmd.Attempt attempt) {
                return submitLeaf(() -> attempt.fn().call());
            }
            if (cmd instanceof Cmd.Run run) {
                return submitLeaf(() -> {
                    run.task().run();
                    return NoopMsg.INSTANCE;
                });
            }
            if (cmd instanceof Cmd.Tick tick) {
                return executeTick(tick);
            }
            if (cmd instanceof Cmd.Quit) {
                if (!closed) {
                    sink.accept(QuitMsg.INSTANCE);
                }
                return CompletableFuture.completedFuture(true);
            }
            if (cmd instanceof Cmd.Batch batch) {
                final List<Cmd> children = batch.cmds();
                final List<CompletableFuture<Boolean>> futures = new ArrayList<>(children.size());
                for (final Cmd child : children) {
                    futures.add(execute(child));
                }
                final CompletableFuture<?>[] array = futures.toArray(CompletableFuture[]::new);
                return CompletableFuture.allOf(array).thenApply(ignored -> {
                    for (final CompletableFuture<Boolean> future : futures) {
                        if (Boolean.TRUE.equals(future.getNow(false))) {
                            return true;
                        }
                    }
                    return false;
                });
            }
            if (cmd instanceof Cmd.Sequence sequence) {
                return executeSequence(sequence.cmds());
            }
        } catch (final Throwable failure) {
            if (!closed) {
                sink.accept(new CmdFailedMsg(failure));
            }
        }
        return CompletableFuture.completedFuture(false);
    }

    private CompletableFuture<Boolean> executeSequence(final List<Cmd> children) {
        if (children.isEmpty() || closed) {
            return CompletableFuture.completedFuture(false);
        }
        CompletableFuture<Boolean> chain = execute(children.get(0));
        for (int i = 1; i < children.size(); i++) {
            final Cmd next = children.get(i);
            chain = chain.thenCompose(quit -> Boolean.TRUE.equals(quit) || closed
                    ? CompletableFuture.completedFuture(true)
                    : execute(next));
        }
        return chain;
    }

    private CompletableFuture<Boolean> submitLeaf(final Callable<Msg> work) {
        try {
            return CompletableFuture.supplyAsync(() -> {
                if (closed) {
                    return false;
                }
                try {
                    final Msg result = work.call();
                    if (!closed) {
                        sink.accept(result == null ? NoopMsg.INSTANCE : result);
                    }
                } catch (final Throwable failure) {
                    if (failure instanceof InterruptedException) {
                        Thread.currentThread().interrupt();
                    }
                    if (!closed) {
                        sink.accept(new CmdFailedMsg(failure));
                    }
                }
                return false;
            }, workers);
        } catch (final RejectedExecutionException e) {
            return CompletableFuture.completedFuture(false);
        }
    }

    private CompletableFuture<Boolean> executeTick(final Cmd.Tick tick) {
        final CompletableFuture<Boolean> done = new CompletableFuture<>();
        final AtomicReference<Cancellable> handleRef = new AtomicReference<>(Cancellable.NONE);
        final AtomicBoolean fired = new AtomicBoolean();
        final Runnable fire = () -> {
            fired.set(true);
            pendingTicks.remove(handleRef.get());
            if (closed) {
                done.complete(false);
                return;
            }
            try {
                final Msg result = tick.msg().get();
                if (!closed) {
                    sink.accept(result == null ? NoopMsg.INSTANCE : result);
                }
            } catch (final Throwable failure) {
                if (failure instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                if (!closed) {
                    sink.accept(new CmdFailedMsg(failure));
                }
            }
            done.complete(false);
        };
        try {
            final Cancellable handle = scheduler.schedule(tick.after(), fire);
            handleRef.set(handle);
            pendingTicks.add(handle);
            if (fired.get() || closed) {
                // The tick fired (or the runner closed) before it could be
                // registered; never leave an already-finished handle behind.
                pendingTicks.remove(handle);
                if (closed) {
                    handle.cancel();
                }
            }
        } catch (final Throwable failure) {
            if (!closed) {
                sink.accept(new CmdFailedMsg(failure));
            }
            done.complete(false);
        }
        return done;
    }
}
