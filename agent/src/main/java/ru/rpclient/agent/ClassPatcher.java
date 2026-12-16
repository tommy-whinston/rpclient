package ru.rpclient.agent;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.IllegalClassFormatException;
import java.security.ProtectionDomain;
import java.util.Map;

/**
 * Трансформер классов клиента.
 *
 * <p>Патчи хранятся в {@link #PATCHES}: ключ — имя класса в JVM-нотации
 * ({@code "net/minecraft/client/gui/screens/TitleScreen"}), значение — функция,
 * меняющая байткод через ASM. Пока карта пуста: на этом этапе собирается только
 * основа, конкретные патчи добавляются отдельно.</p>
 *
 * <p>Важно: в запуске с Fabric классы игры находятся в intermediary-неймспейсе,
 * поэтому имена целей нужно ремапить в intermediary на этапе сборки агента.</p>
 */
public final class ClassPatcher implements ClassFileTransformer {

    /** Целевые классы и их патчи. Добавлять сюда по мере готовности патчей. */
    private static final Map<String, ClassPatch> PATCHES = Map.of();

    public static int patchCount() {
        return PATCHES.size();
    }

    @Override
    public byte[] transform(
            Module module,
            ClassLoader loader,
            String className,
            Class<?> classBeingRedefined,
            ProtectionDomain protectionDomain,
            byte[] classfileBuffer
    ) throws IllegalClassFormatException {
        if (className == null || loader == null) {
            // Классы bootstrap-загрузчика (JDK) не трогаем.
            return null;
        }

        ClassPatch patch = PATCHES.get(className);
        if (patch == null) {
            return null;
        }

        try {
            byte[] patched = patch.apply(classfileBuffer);
            System.err.println("[RPClient/agent] patched " + className);
            return patched;
        } catch (Throwable error) {
            // Ошибка патча не должна ронять игру: возвращаем исходный класс.
            System.err.println("[RPClient/agent] patch failed for " + className + ": " + error);
            return null;
        }
    }
}
