package ru.rpclient.agent.hooks;

/**
 * Кастомный рендер кнопок и слайдеров (без текстур и ресурспаков).
 *
 * <p>Вызывается из пропатченных методов {@code PressableWidget.renderButton} и
 * {@code SliderWidget.renderButton}. Все вызовы к игре — через рефлексию ({@link Mc}),
 * чтобы классы агента не зависели от загрузчика классов Fabric.</p>
 */
public final class UiHook {
    private static final String DRAW_CONTEXT = "net.minecraft.class_332";
    private static final String MINECRAFT_CLIENT = "net.minecraft.class_310";

    private static final String F_X = "field_22760";
    private static final String F_Y = "field_22761";
    private static final String F_WIDTH = "field_22758";
    private static final String F_HEIGHT = "field_22759";
    private static final String F_ACTIVE = "field_22763";
    private static final String F_ALPHA = "field_22765";
    private static final String F_SLIDER_VALUE = "field_22753";

    private static final String DESC_FILL = "(IIIII)V";
    private static final String DESC_DRAW_MESSAGE = "(Lnet/minecraft/class_332;Lnet/minecraft/class_327;I)V";
    private static final String DESC_SCROLLABLE_TEXT = "(Lnet/minecraft/class_332;Lnet/minecraft/class_327;II)V";

    private static volatile Object cachedTextRenderer;

    private UiHook() {
    }

    // ------------------------------------------------------------------
    // Кнопки
    // ------------------------------------------------------------------

    public static void renderButton(Object button, Object context, int mouseX, int mouseY, float delta) {
        try {
            int x = Mc.getInt(button, F_X);
            int y = Mc.getInt(button, F_Y);
            int width = Mc.getInt(button, F_WIDTH);
            int height = Mc.getInt(button, F_HEIGHT);
            boolean active = Mc.getBool(button, F_ACTIVE);
            float alpha = Mc.getFloat(button, F_ALPHA);
            boolean hovered = active
                    && mouseX >= x && mouseX < x + width
                    && mouseY >= y && mouseY < y + height;

            // Высокие кнопки (главная на титульном экране) — всегда акцентные.
            boolean primary = height >= 23;

            drawButton(context, x, y, width, height, primary, active, hovered, alpha);

            int textColor;
            if (!active) {
                textColor = 0xFF7C859E;
            } else if (hovered || primary) {
                textColor = 0xFFFFFFFF;
            } else {
                textColor = 0xFFE8ECF6;
            }
            textColor = applyAlpha(textColor, alpha);

            Object textRenderer = textRenderer(button);
            Mc.call(button, "method_48589", DESC_DRAW_MESSAGE, context, textRenderer, textColor);
        } catch (Throwable error) {
            HookLog.error("ui.renderButton", error);
        }
    }

    private static void drawButton(
            Object context,
            int x,
            int y,
            int width,
            int height,
            boolean primary,
            boolean active,
            boolean hovered,
            float alpha
    ) {
        int radius = Math.min(height / 2, primary ? 6 : 5);

        // Лёгкая тень под кнопкой.
        fillRounded(
                context, x, y + 2, width, height, radius,
                applyAlpha(0x33000000, alpha), applyAlpha(0x26000000, alpha)
        );

        int border;
        int top;
        int bottom;
        int highlight;
        int bottomLine;

        if (!active) {
            border = 0xFF262B3E;
            top = 0xFF1A1E2D;
            bottom = 0xFF131622;
            highlight = 0x08FFFFFF;
            bottomLine = 0x30000000;
        } else if (primary) {
            if (hovered) {
                fillRounded(
                        context, x - 2, y - 2, width + 4, height + 4, radius + 2,
                        applyAlpha(0x407C6CFF, alpha), applyAlpha(0x404D8DFF, alpha)
                );
                border = 0xFFCFC7FF;
                top = 0xFF9182FF;
                bottom = 0xFF5C9BFF;
                highlight = 0x45FFFFFF;
            } else {
                border = 0xFFA79CFF;
                top = 0xFF7C6CFF;
                bottom = 0xFF4D8DFF;
                highlight = 0x3DFFFFFF;
            }
            bottomLine = 0x40000000;
        } else if (hovered) {
            fillRounded(
                    context, x - 2, y - 2, width + 4, height + 4, radius + 2,
                    applyAlpha(0x387C6CFF, alpha), applyAlpha(0x384D8DFF, alpha)
            );
            border = 0xFFB6ABFF;
            top = 0xFF7464F8;
            bottom = 0xFF4E86F2;
            highlight = 0x3DFFFFFF;
            bottomLine = 0x40000000;
        } else {
            border = 0xFF363D5E;
            top = 0xFF252B47;
            bottom = 0xFF191D32;
            highlight = 0x14FFFFFF;
            bottomLine = 0x38000000;
        }

        fillRounded(context, x, y, width, height, radius, applyAlpha(border, alpha), applyAlpha(border, alpha));
        fillRounded(
                context, x + 1, y + 1, width - 2, height - 2, Math.max(1, radius - 1),
                applyAlpha(top, alpha), applyAlpha(bottom, alpha)
        );

        // Блик сверху и тёмная линия снизу для «стеклянного» объёма.
        int sheenInset = radius + 1;
        if (width > sheenInset * 2 + 2) {
            fill(context, x + sheenInset, y + 2, x + width - sheenInset, y + 3, applyAlpha(highlight, alpha));
            fill(
                    context, x + sheenInset, y + height - 2, x + width - sheenInset, y + height - 1,
                    applyAlpha(bottomLine, alpha)
            );
        }
    }

    // ------------------------------------------------------------------
    // Слайдеры
    // ------------------------------------------------------------------

    public static void renderSlider(Object slider, Object context, int mouseX, int mouseY, float delta) {
        try {
            int x = Mc.getInt(slider, F_X);
            int y = Mc.getInt(slider, F_Y);
            int width = Mc.getInt(slider, F_WIDTH);
            int height = Mc.getInt(slider, F_HEIGHT);
            boolean active = Mc.getBool(slider, F_ACTIVE);
            float alpha = Mc.getFloat(slider, F_ALPHA);
            double value = Mc.getDouble(slider, F_SLIDER_VALUE);
            value = Math.max(0.0, Math.min(1.0, value));

            boolean hovered = active
                    && mouseX >= x && mouseX < x + width
                    && mouseY >= y && mouseY < y + height;

            int trackHeight = 6;
            int trackY = y + (height - trackHeight) / 2;

            int trackBorder = active ? 0xFF303759 : 0xFF252A3C;
            fillRounded(
                    context, x, trackY, width, trackHeight, 3,
                    applyAlpha(trackBorder, alpha), applyAlpha(trackBorder, alpha)
            );
            fillRounded(
                    context, x + 1, trackY + 1, width - 2, trackHeight - 2, 2,
                    applyAlpha(0xFF0E111B, alpha), applyAlpha(0xFF0B0E16, alpha)
            );

            int knobWidth = 10;
            int knobHeight = Math.max(10, height - 6);
            int knobX = x + (int) Math.round(value * (width - knobWidth));
            int knobY = y + (height - knobHeight) / 2;

            // Заполненная часть трека.
            int fillEnd = Math.max(x + 2, knobX + knobWidth / 2);
            int fillWidth = Math.min(width - 2, fillEnd - (x + 1));
            if (fillWidth > 0) {
                int fillTop = active ? 0xFF8B7BFF : 0xFF4A516E;
                int fillBottom = active ? 0xFF4D8DFF : 0xFF343A52;
                fillRounded(
                        context, x + 1, trackY + 1, fillWidth, trackHeight - 2, 2,
                        applyAlpha(fillTop, alpha), applyAlpha(fillBottom, alpha)
                );
            }

            // Ползунок.
            if (active) {
                int glow = hovered ? 0x553A2F8F : 0x267C6CFF;
                fillRounded(
                        context, knobX - 1, knobY - 1, knobWidth + 2, knobHeight + 2, 5,
                        applyAlpha(glow, alpha), applyAlpha(glow, alpha)
                );
                int knobBorder = hovered ? 0xFFC9BFFF : 0xFF4A5375;
                fillRounded(
                        context, knobX, knobY, knobWidth, knobHeight, 4,
                        applyAlpha(knobBorder, alpha), applyAlpha(knobBorder, alpha)
                );
                fillRounded(
                        context, knobX + 1, knobY + 1, knobWidth - 2, knobHeight - 2, 3,
                        applyAlpha(hovered ? 0xFFFFFFFF : 0xFFE6EAF6, alpha),
                        applyAlpha(hovered ? 0xFFD6CEFF : 0xFFAAB4D4, alpha)
                );
                fill(
                        context, knobX + 3, knobY + 2, knobX + knobWidth - 3, knobY + 3,
                        applyAlpha(0x66FFFFFF, alpha)
                );
            } else {
                fillRounded(
                        context, knobX, knobY, knobWidth, knobHeight, 4,
                        applyAlpha(0xFF2A2F44, alpha), applyAlpha(0xFF2A2F44, alpha)
                );
                fillRounded(
                        context, knobX + 1, knobY + 1, knobWidth - 2, knobHeight - 2, 3,
                        applyAlpha(0xFF1C2030, alpha), applyAlpha(0xFF161926, alpha)
                );
            }

            Object textRenderer = textRenderer(slider);
            int textColor = active ? 0xFFFFFFFF : 0xFF7C859E;
            Mc.call(
                    slider, "method_49604", DESC_SCROLLABLE_TEXT,
                    context, textRenderer, 2, applyAlpha(textColor, alpha)
            );
        } catch (Throwable error) {
            HookLog.error("ui.renderSlider", error);
        }
    }

    // ------------------------------------------------------------------
    // Примитивы
    // ------------------------------------------------------------------

    static void fill(Object context, int x1, int y1, int x2, int y2, int color) {
        if (x2 <= x1 || y2 <= y1) {
            return;
        }
        Mc.call(context, "method_25294", DESC_FILL, x1, y1, x2, y2, color);
    }

    /** Рисует прямоугольник со скруглёнными углами и вертикальным градиентом (по строкам в 1 GUI-пиксель). */
    static void fillRounded(
            Object context,
            int x,
            int y,
            int width,
            int height,
            int radius,
            int topColor,
            int bottomColor
    ) {
        if (width <= 0 || height <= 0) {
            return;
        }
        if (radius <= 0) {
            if (topColor == bottomColor) {
                fill(context, x, y, x + width, y + height, topColor);
            } else {
                for (int row = 0; row < height; row++) {
                    float t = height <= 1 ? 0f : (float) row / (float) (height - 1);
                    fill(context, x, y + row, x + width, y + row + 1, lerpColor(topColor, bottomColor, t));
                }
            }
            return;
        }
        int r = Math.min(radius, Math.min(width, height) / 2);
        for (int row = 0; row < height; row++) {
            int inset = cornerInset(row, height, r);
            int left = x + inset;
            int right = x + width - inset;
            if (right <= left) {
                continue;
            }
            int color = topColor == bottomColor
                    ? topColor
                    : lerpColor(topColor, bottomColor, height <= 1 ? 0f : (float) row / (float) (height - 1));
            fill(context, left, y + row, right, y + row + 1, color);
        }
    }

    private static int cornerInset(int row, int height, int radius) {
        int distance = Math.min(row, height - 1 - row);
        if (distance >= radius) {
            return 0;
        }
        double dy = radius - distance - 0.5;
        double remaining = radius * (double) radius - dy * dy;
        double inset = radius - Math.sqrt(Math.max(0.0, remaining));
        return (int) Math.round(inset);
    }

    static void fillCircle(Object context, int centerX, int centerY, int radius, int color) {
        double r2 = (double) radius * radius;
        for (int dy = -radius; dy <= radius; dy++) {
            int half = (int) Math.round(Math.sqrt(Math.max(0.0, r2 - (double) dy * dy)));
            if (half > 0) {
                fill(context, centerX - half, centerY + dy, centerX + half, centerY + dy + 1, color);
            }
        }
    }

    static void fillRing(
            Object context, int centerX, int centerY, int radius, int thickness, int color
    ) {
        double outer2 = (double) radius * radius;
        double innerR = Math.max(0.0, radius - thickness);
        double inner2 = innerR * innerR;
        for (int dy = -radius; dy <= radius; dy++) {
            int outer = (int) Math.round(Math.sqrt(Math.max(0.0, outer2 - (double) dy * dy)));
            if (outer <= 0) {
                continue;
            }
            int inner = Math.abs(dy) < innerR
                    ? (int) Math.round(Math.sqrt(Math.max(0.0, inner2 - (double) dy * dy)))
                    : -1;
            if (inner < 0) {
                fill(context, centerX - outer, centerY + dy, centerX + outer, centerY + dy + 1, color);
            } else {
                fill(context, centerX - outer, centerY + dy, centerX - inner, centerY + dy + 1, color);
                fill(context, centerX + inner, centerY + dy, centerX + outer, centerY + dy + 1, color);
            }
        }
    }

    static int lerpColor(int from, int to, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int fromA = (from >>> 24) & 0xFF;
        int fromR = (from >>> 16) & 0xFF;
        int fromG = (from >>> 8) & 0xFF;
        int fromB = from & 0xFF;
        int toA = (to >>> 24) & 0xFF;
        int toR = (to >>> 16) & 0xFF;
        int toG = (to >>> 8) & 0xFF;
        int toB = to & 0xFF;
        int a = Math.round(fromA + (toA - fromA) * t);
        int r = Math.round(fromR + (toR - fromR) * t);
        int g = Math.round(fromG + (toG - fromG) * t);
        int b = Math.round(fromB + (toB - fromB) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    static int applyAlpha(int color, float alpha) {
        float clamped = Math.max(0f, Math.min(1f, alpha));
        int a = Math.round(((color >>> 24) & 0xFF) * clamped);
        return (a << 24) | (color & 0x00FFFFFF);
    }

    private static Object textRenderer(Object anchor) {
        Object renderer = cachedTextRenderer;
        if (renderer == null) {
            Object client = Mc.callStatic(
                    MINECRAFT_CLIENT, "method_1551", "()Lnet/minecraft/class_310;", anchor
            );
            renderer = Mc.getField(client, "field_1772");
            cachedTextRenderer = renderer;
        }
        return renderer;
    }
}
