package org.Fluxoah.treeCutter.utils.scheduler;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public final class FoliaSchedulerAdapter implements SchedulerAdapter {

    private static final String SCHEDULER_PACKAGE = "io.papermc.paper.threadedregions.scheduler";

    private final JavaPlugin plugin;
    private final Object globalScheduler;
    private final Object asyncScheduler;

    private final Method globalRun;
    private final Method globalRunDelayed;
    private final Method globalRunAtFixedRate;
    private final Method globalExecute;

    private final Method asyncRunNow;
    private final Method asyncRunAtFixedRate;

    private final Method playerGetScheduler;
    private final Method entityRunAtFixedRate;

    private final Method scheduledTaskCancel;

    public FoliaSchedulerAdapter(JavaPlugin plugin) {
        this.plugin = plugin;
        try {
            Object server = plugin.getServer();
            Class<?> serverClass = server.getClass();

            this.globalScheduler = serverClass.getMethod("getGlobalRegionScheduler").invoke(server);
            this.asyncScheduler = serverClass.getMethod("getAsyncScheduler").invoke(server);

            Class<?> globalCls = globalScheduler.getClass();
            Method gRun = null;
            Method gRunDelayed = null;
            Method gRunAtFixedRate = null;
            Method gExecute = null;
            for (Method method : globalCls.getMethods()) {
                if (!method.getDeclaringClass().getName().startsWith(SCHEDULER_PACKAGE)) {
                    continue;
                }
                switch (method.getName()) {
                    case "run":
                        if (gRun == null) gRun = method;
                        break;
                    case "runDelayed":
                        if (gRunDelayed == null) gRunDelayed = method;
                        break;
                    case "runAtFixedRate":
                        if (gRunAtFixedRate == null) gRunAtFixedRate = method;
                        break;
                    case "execute":
                        if (gExecute == null) gExecute = method;
                        break;
                    default:
                        break;
                }
            }
            this.globalRun = gRun;
            this.globalRunDelayed = gRunDelayed;
            this.globalRunAtFixedRate = gRunAtFixedRate;
            this.globalExecute = gExecute;

            Class<?> asyncCls = asyncScheduler.getClass();
            this.asyncRunNow = method(asyncCls, "runNow", Plugin.class, Runnable.class);
            this.asyncRunAtFixedRate = method(asyncCls, "runAtFixedRate",
                    Plugin.class, Runnable.class, long.class, TimeUnit.class, long.class, TimeUnit.class);

            this.playerGetScheduler = Player.class.getMethod("getScheduler");
            Class<?> entitySchedulerCls = Class.forName(SCHEDULER_PACKAGE + ".EntityScheduler");
            this.entityRunAtFixedRate = method(entitySchedulerCls, "runAtFixedRate",
                    Plugin.class, Consumer.class, Runnable.class, long.class, long.class);

            this.scheduledTaskCancel = Class.forName(SCHEDULER_PACKAGE + ".ScheduledTask").getMethod("cancel");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialise the Folia scheduler adapter", ex);
        }
    }

    private static Method method(Class<?> type, String name, Class<?>... params) throws NoSuchMethodException {
        return type.getMethod(name, params);
    }

    @Override
    public boolean isFolia() {
        return true;
    }

    @Override
    public void runGlobal(Runnable task) {
        try {
            if (globalExecute != null) {
                globalExecute.invoke(globalScheduler, plugin, task);
            } else if (globalRun != null) {
                Consumer<Object> consumer = ignored -> task.run();
                globalRun.invoke(globalScheduler, plugin, consumer);
            } else {
                throw new IllegalStateException("GlobalRegionScheduler has no run/execute method");
            }
        } catch (IllegalAccessException | InvocationTargetException ex) {
            throw new RuntimeException("Failed to schedule global task", ex);
        }
    }

    @Override
    public void runAsync(Runnable task) {
        try {
            asyncRunNow.invoke(asyncScheduler, plugin, task);
        } catch (IllegalAccessException | InvocationTargetException ex) {
            throw new RuntimeException("Failed to schedule async task", ex);
        }
    }

    @Override
    public Task runGlobalLater(Runnable task, long delayTicks) {
        Consumer<Object> consumer = ignored -> task.run();
        return wrapInvoke(() -> globalRunDelayed.invoke(globalScheduler, plugin, consumer, delayTicks));
    }

    @Override
    public Task runGlobalTimer(Runnable task, long delayTicks, long periodTicks) {
        Consumer<Object> consumer = ignored -> task.run();
        return wrapInvoke(() -> globalRunAtFixedRate.invoke(globalScheduler, plugin, consumer, delayTicks, periodTicks));
    }

    @Override
    public Task runAsyncTimer(Runnable task, long delayTicks, long periodTicks) {
        return wrapInvoke(() -> asyncRunAtFixedRate.invoke(asyncScheduler, plugin, task,
                delayTicks * 50L, TimeUnit.MILLISECONDS, periodTicks * 50L, TimeUnit.MILLISECONDS));
    }

    @Override
    public Task runEntityTimer(Player player, Consumer<Task> action, long delayTicks, long periodTicks) {
        try {
            Object entityScheduler = playerGetScheduler.invoke(player);
            Consumer<Object> onTick = scheduledTask -> {
                Task wrapper = new ScheduledTaskWrapper(scheduledTask, scheduledTaskCancel);
                action.accept(wrapper);
            };
            Runnable retired = () -> {
            };
            Object scheduledTask = entityRunAtFixedRate.invoke(entityScheduler, plugin, onTick, retired, delayTicks, periodTicks);
            return new ScheduledTaskWrapper(scheduledTask, scheduledTaskCancel);
        } catch (IllegalAccessException | InvocationTargetException ex) {
            throw new RuntimeException("Failed to schedule entity task", ex);
        }
    }

    private Task wrapInvoke(ThrowingSupplier supplier) {
        try {
            return new ScheduledTaskWrapper(supplier.get(), scheduledTaskCancel);
        } catch (InvocationTargetException | IllegalAccessException ex) {
            throw new RuntimeException("Failed to schedule task", ex);
        }
    }

    @FunctionalInterface
    private interface ThrowingSupplier {
        Object get() throws InvocationTargetException, IllegalAccessException;
    }

    private static final class ScheduledTaskWrapper implements Task {
        private final Object delegate;
        private final Method cancelMethod;

        ScheduledTaskWrapper(Object delegate, Method cancelMethod) {
            this.delegate = delegate;
            this.cancelMethod = cancelMethod;
        }

        @Override
        public void cancel() {
            try {
                cancelMethod.invoke(delegate);
            } catch (IllegalAccessException | InvocationTargetException ex) {
                throw new RuntimeException("Failed to cancel scheduled task", ex);
            }
        }
    }
}
