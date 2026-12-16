package ru.rpclient.agent;

import java.lang.instrument.Instrumentation;

/**
 * Точка входа Java-агента RPClient.
 *
 * <p>Подключается лаунчером через {@code -javaagent:<game>/agent/rpclient-agent.jar}.
 * Агент стартует до {@code main} игры и регистрирует {@link ClassPatcher}. На базовом
 * этапе список патчей пуст — каркас готов для их добавления.</p>
 */
public final class RPClientAgent {

    private static final String PREFIX = "[RPClient/agent] ";

    private RPClientAgent() {
    }

    public static void premain(String agentArgs, Instrumentation instrumentation) {
        System.err.println(PREFIX + "starting (base skeleton)");

        boolean enabled = !"false".equalsIgnoreCase(
                System.getProperty("rpclient.agent.enabled", "true")
        );
        if (enabled) {
            instrumentation.addTransformer(new ClassPatcher(), false);
        }

        System.err.println(PREFIX + "patches registered: " + ClassPatcher.patchCount());
    }

    /**
     * Позволяет подключить агент динамически (например, для отладки).
     */
    public static void agentmain(String agentArgs, Instrumentation instrumentation) {
        premain(agentArgs, instrumentation);
    }
}
