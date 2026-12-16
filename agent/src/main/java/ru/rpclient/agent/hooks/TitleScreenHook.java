package ru.rpclient.agent.hooks;

import java.util.List;
import java.util.Random;

/**
 * Полностью кастомный титульный экран RPClient: свой фон, логотип и раскладка кнопок.
 *
 * <p>{@link #onInit(Object)} вызывается в конце {@code TitleScreen.init()}: прячет
 * «Одиночная игра» и Realms, переставляет остальные кнопки. {@link #render} заменяет
 * {@code TitleScreen.render(...)}: рисует фон и логотип, затем рендерит дочерние виджеты
 * (у которых уже пропатчен рендер кнопок в {@link UiHook}).</p>
 */
public final class TitleScreenHook {
    private static final String TEXT = "net.minecraft.class_2561";
    private static final String DRAWABLE = "net.minecraft.class_4068";
    private static final String MATRIX_STACK = "net.minecraft.class_4587";

    private static final String F_X = "field_22760";
    private static final String F_Y = "field_22761";
    private static final String F_WIDTH = "field_22758";
    private static final String F_HEIGHT = "field_22759";
    private static final String F_ACTIVE = "field_22763";
    private static final String F_VISIBLE = "field_22764";
    private static final String F_SCREEN_WIDTH = "field_22789";
    private static final String F_SCREEN_HEIGHT = "field_22790";
    private static final String F_SCREEN_TEXT_RENDERER = "field_22793";
    private static final String F_REALMS_NOTIFICATION = "field_2592";
    private static final String F_MESSAGE = "field_22754";

    private static final String DESC_CHILDREN = "()Ljava/util/List;";
    private static final String DESC_LITERAL = "(Ljava/lang/String;)Lnet/minecraft/class_5250;";
    private static final String DESC_SET_MESSAGE = "(Lnet/minecraft/class_2561;)V";
    private static final String DESC_DRAW_TEXT = "(Lnet/minecraft/class_327;Ljava/lang/String;IIIZ)I";
    private static final String DESC_TEXT_WIDTH = "(Ljava/lang/String;)I";
    private static final String DESC_RENDER_CHILD = "(Lnet/minecraft/class_332;IIF)V";
    private static final String DESC_PUSH = "()V";
    private static final String DESC_POP = "()V";
    private static final String DESC_TRANSLATE_3F = "(FFF)V";
    private static final String DESC_SCALE = "(FFF)V";

    private TitleScreenHook() {
    }

    // ------------------------------------------------------------------
    // init(): раскладка кнопок
    // ------------------------------------------------------------------

    public static void onInit(Object screen) {
        try {
            List<?> children = children(screen);

            // Убираем Realms-уведомления (и их иконку/клики) с титульного экрана.
            Mc.setField(screen, F_REALMS_NOTIFICATION, null);

            if (children == null || children.size() < 7) {
                return;
            }

            int width = Mc.getInt(screen, F_SCREEN_WIDTH);
            int height = Mc.getInt(screen, F_SCREEN_HEIGHT);

            int mainWidth = 210;
            int mainHeight = 24;
            int mainX = width / 2 - mainWidth / 2;
            int mainY = height - 126;
            int rowY = height - 96;

            // 0 — «Одиночная игра» (вырезаем), 1 — «Сетевая игра», 2 — Realms (вырезаем).
            Object singleplayer = children.get(0);
            setVisible(singleplayer, false);
            setActive(singleplayer, false);

            Object multiplayer = children.get(1);
            setBounds(multiplayer, mainX, mainY, mainWidth, mainHeight);
            setVisible(multiplayer, true);
            setMessage(multiplayer, "ИГРАТЬ");

            Object realms = children.get(2);
            setVisible(realms, false);
            setActive(realms, false);

            // 3 — язык (иконка 20×20), 4 — настройки, 5 — выход, 6 — спец. возможности (иконка 20×20).
            setBounds(children.get(3), width / 2 - 124, rowY, 20, 20);

            Object options = children.get(4);
            setBounds(options, width / 2 - 100, rowY, 98, 20);
            setMessage(options, "Настройки");

            Object quit = children.get(5);
            setBounds(quit, width / 2 + 2, rowY, 98, 20);
            setMessage(quit, "Выход");

            setBounds(children.get(6), width / 2 + 104, rowY, 20, 20);

            // 7 — копирайт Mojang (PressableTextWidget), остаётся на своём месте внизу справа.
        } catch (Throwable error) {
            HookLog.error("title.onInit", error);
        }
    }

    // ------------------------------------------------------------------
    // render(): полностью свой титульный экран
    // ------------------------------------------------------------------

    public static void render(Object screen, Object context, int mouseX, int mouseY, float delta) {
        try {
            int width = Mc.getInt(screen, F_SCREEN_WIDTH);
            int height = Mc.getInt(screen, F_SCREEN_HEIGHT);
            Object textRenderer = Mc.getField(screen, F_SCREEN_TEXT_RENDERER);

            drawBackground(context, width, height);
            drawTitle(context, textRenderer, width, height);

            List<?> children = children(screen);
            if (children != null) {
                Class<?> drawable = Mc.cls(DRAWABLE, context);
                for (Object child : children) {
                    if (!drawable.isInstance(child)) {
                        continue;
                    }
                    try {
                        Mc.call(child, "method_25394", DESC_RENDER_CHILD, context, mouseX, mouseY, delta);
                    } catch (Throwable error) {
                        HookLog.error("title.childRender", error);
                    }
                }
            }

            // Подпись внизу слева.
            drawText(context, textRenderer, "RPClient 0.1.0", 6, height - 10, 0xFF5F6980);
        } catch (Throwable error) {
            HookLog.error("title.render", error);
        }
    }

    private static void drawBackground(Object context, int width, int height) {
        // Базовый вертикальный градиент: тёмный индиго сверху → почти чёрный снизу.
        Mc.call(context, "method_25296", "(IIIIII)V", 0, 0, width, height, 0xFF171C3A, 0xFF080A11);

        // Фиолетовое свечение справа сверху + декоративные кольца.
        int glowX = width - 46;
        int glowY = 38;
        UiHook.fillCircle(context, glowX, glowY, 84, 0x0D7C6CFF);
        UiHook.fillCircle(context, glowX, glowY, 64, 0x107C6CFF);
        UiHook.fillCircle(context, glowX, glowY, 46, 0x157C6CFF);
        UiHook.fillCircle(context, glowX, glowY, 28, 0x1B7C6CFF);
        UiHook.fillRing(context, glowX, glowY, 56, 1, 0x22FFFFFF);
        UiHook.fillRing(context, glowX, glowY, 78, 1, 0x12FFFFFF);

        // Голубое свечение слева снизу.
        int cyanX = 34;
        int cyanY = height - 26;
        UiHook.fillCircle(context, cyanX, cyanY, 72, 0x0938D6F5);
        UiHook.fillCircle(context, cyanX, cyanY, 52, 0x0D38D6F5);
        UiHook.fillCircle(context, cyanX, cyanY, 34, 0x1238D6F5);

        // Звёзды (детерминированные, чтобы не мерцали).
        Random random = new Random(0x5250434CL);
        for (int i = 0; i < 34; i++) {
            int x = 8 + random.nextInt(Math.max(1, width - 16));
            int y = 8 + random.nextInt(Math.max(1, height - 16));
            int kind = random.nextInt(3);
            int alpha = 34 + random.nextInt(52);
            int rgb = kind == 0 ? 0xB9B0FF : (kind == 1 ? 0x9FDFFF : 0xFFFFFF);
            int color = (alpha << 24) | rgb;
            int size = random.nextInt(5) == 0 ? 2 : 1;
            UiHook.fill(context, x, y, x + size, y + size, color);
        }
    }

    private static void drawTitle(Object context, Object textRenderer, int width, int height) {
        String logo = "RPCLIENT";
        int[] charWidths = new int[logo.length()];
        int totalWidth = 0;
        for (int i = 0; i < logo.length(); i++) {
            charWidths[i] = textWidth(textRenderer, String.valueOf(logo.charAt(i)));
            totalWidth += charWidths[i];
        }

        int mainY = height - 126;
        int logoY = Math.max(16, (int) (height * 0.135f));
        float scale = Math.min(5.5f, Math.max(2.8f, (width * 0.48f) / Math.max(1, totalWidth)));
        // Если окно маленькое, уменьшаем логотип, чтобы он не наезжал на кнопки.
        float maxScaleByHeight = (mainY - 8 - 34 - logoY) / 9.0f;
        scale = Math.min(scale, Math.max(2.2f, maxScaleByHeight));

        float startX = (width - totalWidth * scale) / 2.0f;
        Object matrices = Mc.call(context, "method_51448", "()Lnet/minecraft/class_4587;");

        float cursorX = startX;
        for (int i = 0; i < logo.length(); i++) {
            String character = String.valueOf(logo.charAt(i));
            float t = logo.length() <= 1 ? 0f : (float) i / (float) (logo.length() - 1);
            int color = UiHook.lerpColor(0xFFB3A6FF, 0xFF4ADFFF, t);

            // Тёмная тень (отдельный сдвиг в логических пикселях).
            Mc.call(matrices, "method_22903", DESC_PUSH);
            Mc.call(matrices, "method_46416", DESC_TRANSLATE_3F, cursorX + 2.5f, logoY + 3.5f, 0f);
            Mc.call(matrices, "method_22905", DESC_SCALE, scale, scale, 1.0f);
            drawText(context, textRenderer, character, 0, 0, 0xD9050710);
            Mc.call(matrices, "method_22909", DESC_POP);

            // Основная градиентная буква.
            Mc.call(matrices, "method_22903", DESC_PUSH);
            Mc.call(matrices, "method_46416", DESC_TRANSLATE_3F, cursorX, logoY, 0f);
            Mc.call(matrices, "method_22905", DESC_SCALE, scale, scale, 1.0f);
            drawText(context, textRenderer, character, 0, 0, color);
            Mc.call(matrices, "method_22909", DESC_POP);

            cursorX += charWidths[i] * scale;
        }

        // Градиентная полоска-подчёркивание под логотипом.
        int barY = logoY + Math.round(9.0f * scale) + 8;
        int barWidth = 56;
        int barX = width / 2 - barWidth / 2;
        for (int i = 0; i < barWidth; i += 2) {
            int color = UiHook.lerpColor(0xFF7C6CFF, 0xFF38D6F5, (float) i / (float) (barWidth - 1));
            UiHook.fill(context, barX + i, barY, barX + i + 2, barY + 2, color);
        }

        String subtitle = "MINECRAFT 1.20.1  •  FABRIC";
        int subtitleY = barY + 9;
        int subtitleX = (width - textWidth(textRenderer, subtitle)) / 2;
        drawText(context, textRenderer, subtitle, subtitleX, subtitleY, 0xFF8791A8);
    }

    // ------------------------------------------------------------------
    // Вспомогательные методы
    // ------------------------------------------------------------------

    private static List<?> children(Object screen) {
        return (List<?>) Mc.call(screen, "method_25396", DESC_CHILDREN);
    }

    private static void setBounds(Object widget, int x, int y, int width, int height) {
        Mc.setInt(widget, F_X, x);
        Mc.setInt(widget, F_Y, y);
        Mc.setInt(widget, F_WIDTH, width);
        Mc.setInt(widget, F_HEIGHT, height);
    }

    private static void setVisible(Object widget, boolean visible) {
        Mc.setBool(widget, F_VISIBLE, visible);
    }

    private static void setActive(Object widget, boolean active) {
        Mc.setBool(widget, F_ACTIVE, active);
    }

    private static void setMessage(Object widget, String text) {
        Mc.setField(widget, F_MESSAGE, literal(text, widget));
    }

    private static Object literal(String text, Object anchor) {
        return Mc.callStatic(TEXT, "method_43470", DESC_LITERAL, anchor, text);
    }

    private static int textWidth(Object textRenderer, String text) {
        return ((Number) Mc.call(textRenderer, "method_1727", DESC_TEXT_WIDTH, text)).intValue();
    }

    private static void drawText(
            Object context, Object textRenderer, String text, int x, int y, int color
    ) {
        Mc.call(context, "method_51433", DESC_DRAW_TEXT, textRenderer, text, x, y, color, false);
    }
}
