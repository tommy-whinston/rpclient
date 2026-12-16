package ru.rpclient.agent;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.IllegalClassFormatException;
import java.security.ProtectionDomain;
import java.util.Map;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Трансформер классов клиента (Java-агент, без Fabric-модов).
 *
 * <p>Патчи работают в intermediary-неймспейсе Fabric 1.20.1:</p>
 * <ul>
 *   <li>{@code net/minecraft/class_4264} (PressableWidget) — своя отрисовка кнопок;</li>
 *   <li>{@code net/minecraft/class_357} (SliderWidget) — своя отрисовка слайдеров;</li>
 *   <li>{@code net/minecraft/class_442} (TitleScreen) — новый титульный экран и раскладка.</li>
 * </ul>
 *
 * <p>Логика хуков живёт в {@code ru.rpclient.agent.hooks.*} и общается с игрой через
 * рефлексию, поэтому классы агента не обязаны быть видимы загрузчику Fabric.</p>
 */
public final class ClassPatcher implements ClassFileTransformer {

    private static final String PRESSABLE_WIDGET = "net/minecraft/class_4264";
    private static final String SLIDER_WIDGET = "net/minecraft/class_357";
    private static final String TITLE_SCREEN = "net/minecraft/class_442";

    private static final String RENDER_BUTTON_DESC = "(Lnet/minecraft/class_332;IIF)V";
    private static final String UI_HOOK = "ru/rpclient/agent/hooks/UiHook";
    private static final String TITLE_HOOK = "ru/rpclient/agent/hooks/TitleScreenHook";
    private static final String OBJECT_HOOK_DESC = "(Ljava/lang/Object;Ljava/lang/Object;IIIF)V";

    private static final Map<String, ClassPatch> PATCHES = Map.of(
            PRESSABLE_WIDGET, ClassPatcher::patchPressableWidget,
            SLIDER_WIDGET, ClassPatcher::patchSliderWidget,
            TITLE_SCREEN, ClassPatcher::patchTitleScreen
    );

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
            error.printStackTrace(System.err);
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Патчи
    // ------------------------------------------------------------------

    /**
     * PressableWidget.renderButton(DrawContext, int, int, float) →
     * UiHook.renderButton(Object button, Object context, int mouseX, int mouseY, float delta).
     */
    private static byte[] patchPressableWidget(byte[] original) {
        ClassNode node = read(original);
        boolean changed = false;
        for (MethodNode method : node.methods) {
            if (method.name.equals("method_48579") && method.desc.equals(RENDER_BUTTON_DESC)) {
                replaceWithObjectHook(method, UI_HOOK, "renderButton");
                changed = true;
            }
        }
        if (!changed) {
            throw new IllegalStateException("PressableWidget.renderButton не найден");
        }
        return write(node);
    }

    /**
     * SliderWidget.renderButton(DrawContext, int, int, float) →
     * UiHook.renderSlider(Object slider, Object context, int mouseX, int mouseY, float delta).
     */
    private static byte[] patchSliderWidget(byte[] original) {
        ClassNode node = read(original);
        boolean changed = false;
        for (MethodNode method : node.methods) {
            if (method.name.equals("method_48579") && method.desc.equals(RENDER_BUTTON_DESC)) {
                replaceWithObjectHook(method, UI_HOOK, "renderSlider");
                changed = true;
            }
        }
        if (!changed) {
            throw new IllegalStateException("SliderWidget.renderButton не найден");
        }
        return write(node);
    }

    /**
     * TitleScreen:
     * <ul>
     *   <li>в конец init() добавляем вызов TitleScreenHook.onInit(this);</li>
     *   <li>render(DrawContext, int, int, float) заменяем на TitleScreenHook.render(this, ...).</li>
     * </ul>
     */
    private static byte[] patchTitleScreen(byte[] original) {
        ClassNode node = read(original);
        boolean patchedInit = false;
        boolean patchedRender = false;

        for (MethodNode method : node.methods) {
            if (method.name.equals("method_25426") && method.desc.equals("()V")) {
                // init()V — добавляем вызов перед каждым RETURN.
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (instruction.getOpcode() == Opcodes.RETURN) {
                        InsnList call = new InsnList();
                        call.add(new VarInsnNode(Opcodes.ALOAD, 0));
                        call.add(new MethodInsnNode(
                                Opcodes.INVOKESTATIC,
                                TITLE_HOOK,
                                "onInit",
                                "(Ljava/lang/Object;)V",
                                false
                        ));
                        method.instructions.insertBefore(instruction, call);
                    }
                }
                method.maxStack = Math.max(method.maxStack, 2);
                patchedInit = true;
            }

            if (method.name.equals("method_25394") && method.desc.equals(RENDER_BUTTON_DESC)) {
                replaceWithObjectHook(method, TITLE_HOOK, "render");
                patchedRender = true;
            }
        }

        if (!patchedInit || !patchedRender) {
            throw new IllegalStateException(
                    "TitleScreen: init найден=" + patchedInit + ", render найден=" + patchedRender
            );
        }
        return write(node);
    }

    // ------------------------------------------------------------------
    // ASM-утилиты
    // ------------------------------------------------------------------

    private static void replaceWithObjectHook(MethodNode method, String hookOwner, String hookName) {
        InsnList code = new InsnList();
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new VarInsnNode(Opcodes.ILOAD, 2));
        code.add(new VarInsnNode(Opcodes.ILOAD, 3));
        code.add(new VarInsnNode(Opcodes.FLOAD, 4));
        code.add(new MethodInsnNode(
                Opcodes.INVOKESTATIC,
                hookOwner,
                hookName,
                OBJECT_HOOK_DESC,
                false
        ));
        code.add(new InsnNode(Opcodes.RETURN));

        method.instructions.clear();
        method.tryCatchBlocks.clear();
        method.localVariables = null;
        method.instructions.add(code);
        method.maxStack = Math.max(method.maxStack, 6);
        method.maxLocals = Math.max(method.maxLocals, 5);
    }

    private static ClassNode read(byte[] original) {
        ClassReader reader = new ClassReader(original);
        ClassNode node = new ClassNode();
        reader.accept(node, 0);
        return node;
    }

    private static byte[] write(ClassNode node) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
