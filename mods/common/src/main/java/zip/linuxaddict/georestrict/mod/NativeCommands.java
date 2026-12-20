package zip.linuxaddict.georestrict.mod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import zip.linuxaddict.georestrict.CommandHandler;

public final class NativeCommands {
    private static final AtomicBoolean LAZY_REGISTERED = new AtomicBoolean();

    private NativeCommands() {}

    @SuppressWarnings("unchecked")
    public static void register(Object server, ServerRuntime runtime, Object dispatcher) {
        CommandDispatcher<Object> nativeDispatcher = (CommandDispatcher<Object>) dispatcher;
        var root = nativeDispatcher.register(LiteralArgumentBuilder.<Object>literal("georestrict")
            .requires(runtime::canAdminister)
            .executes(context -> execute(server, runtime, context.getSource(), new String[0]))
            .then(RequiredArgumentBuilder.<Object, String>argument("arguments", StringArgumentType.greedyString())
                .executes(context -> execute(server, runtime, context.getSource(),
                    StringArgumentType.getString(context, "arguments").trim().split("\\s+")))));
        nativeDispatcher.register(LiteralArgumentBuilder.<Object>literal("gr")
            .requires(runtime::canAdminister)
            .executes(context -> execute(server, runtime, context.getSource(), new String[0]))
            .redirect(root));
    }

    @SuppressWarnings("unchecked")
    public static void registerLazy(Object dispatcher) {
        CommandDispatcher<Object> nativeDispatcher = (CommandDispatcher<Object>) dispatcher;
        var root = nativeDispatcher.register(LiteralArgumentBuilder.<Object>literal("georestrict")
            .requires(NativeCommands::canAdminister)
            .executes(context -> executeLazy(context.getSource(), new String[0]))
            .then(RequiredArgumentBuilder.<Object, String>argument("arguments", StringArgumentType.greedyString())
                .executes(context -> executeLazy(context.getSource(),
                    StringArgumentType.getString(context, "arguments").trim().split("\\s+")))));
        nativeDispatcher.register(LiteralArgumentBuilder.<Object>literal("gr")
            .requires(NativeCommands::canAdminister)
            .executes(context -> executeLazy(context.getSource(), new String[0]))
            .redirect(root));
        LAZY_REGISTERED.set(true);
    }

    public static boolean isLazyRegistered() {
        return LAZY_REGISTERED.get();
    }

    private static boolean canAdminister(Object source) {
        Object server = GameAccess.commandServer(source);
        if (server == null) return false;
        ServerRuntime runtime = ServerRuntime.get(server);
        return runtime != null && runtime.canAdminister(source);
    }

    private static int executeLazy(Object source, String[] arguments) {
        Object server = GameAccess.commandServer(source);
        if (server == null) return 0;
        ServerRuntime runtime = ServerRuntime.get(server);
        if (runtime == null) return 0;
        return execute(server, runtime, source, arguments);
    }

    private static int execute(Object server, ServerRuntime runtime, Object source, String[] arguments) {
        runtime.commands().execute(new CommandHandler.Sender() {
            @Override public boolean hasPermission(String permission) { return runtime.canAdminister(source); }
            @Override public void sendMessage(String message) {
                ((Executor) server).execute(() -> GameAccess.sendMessage(source, message));
            }
        }, name -> GameAccess.onlinePlayerIp(server, name), arguments);
        return 1;
    }
}
