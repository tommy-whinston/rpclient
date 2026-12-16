package ru.rpclient.agent.hooks;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Логирование ошибок хуков с троттлингом, чтобы не заспамить лог при рендере. */
final class HookLog {
    private static final Map<String, Long> LAST = new ConcurrentHashMap<>();

    private HookLog() {
    }

    static void error(String where, Throwable error) {
        long now = System.currentTimeMillis();
        Long last = LAST.get(where);
        if (last != null && now - last < 5000L) {
            return;
        }
        LAST.put(where, now);
        System.err.println("[RPClient/agent] " + where + " failed: " + error);
        error.printStackTrace(System.err);
    }
}
