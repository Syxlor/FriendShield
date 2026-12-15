package tasfiq.syxlorstudio.friendshield.client.gui;

import tasfiq.syxlorstudio.friendshield.ui.UiTheme;
import net.minecraft.client.gui.Font;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Reusable modern dark-slate/navy UI widgets driven dynamically by {@link UiTheme}.
 */
public final class UiWidgets {
    private UiWidgets() {
    }

    public static void drawOutline(PoseStack poseStack, int x, int y, int width, int height, int argb) {
        GuiComponent.fill(poseStack, x, y, x + width, y + 1, argb);
        GuiComponent.fill(poseStack, x, y + height - 1, x + width, y + height, argb);
        GuiComponent.fill(poseStack, x, y + 1, x + 1, y + height - 1, argb);
        GuiComponent.fill(poseStack, x + width - 1, y + 1, x + width, y + height - 1, argb);
    }

    public static void drawCard(PoseStack poseStack, int x, int y, int width, int height) {
        drawCard(poseStack, x, y, width, height, UiTheme.BG_CARD, UiTheme.BORDER_SUBTLE);
    }

    public static void drawCard(PoseStack poseStack, int x, int y, int width, int height, int fillArgb, int borderArgb) {
        GuiComponent.fill(poseStack, x, y, x + width, y + height, fillArgb);
        drawOutline(poseStack, x, y, width, height, borderArgb);
    }

    public static int drawBadge(PoseStack poseStack, Font font, String text, int x, int y, int bgArgb, int textRgb) {
        int textW = font.width(text);
        int pillW = textW + 10;
        int pillH = 13;
        GuiComponent.fill(poseStack, x, y, x + pillW, y + pillH, bgArgb);
        font.draw(poseStack, text, x + 5, y + 3, textRgb);
        return pillW;
    }

    public enum ButtonVariant {
        PRIMARY,
        SECONDARY,
        DANGER,
        TAB_ACTIVE,
        TAB_INACTIVE,
        SUBTLE
    }

    /**
     * Modern flat/layered button with semantic visual variants and dynamic accent theming.
     */
    public static final class StyledButton extends AbstractButton {
        private final Font font;
        private final ButtonVariant variant;
        private final Supplier<UiTheme> themeSupplier;
        private final Runnable onPressAction;
        private final int customSwatchRgb;

        public StyledButton(
                Font font,
                int x,
                int y,
                int width,
                int height,
                Component message,
                ButtonVariant variant,
                Supplier<UiTheme> themeSupplier,
                Runnable onPressAction
        ) {
            this(font, x, y, width, height, message, variant, themeSupplier, -1, onPressAction);
        }

        public StyledButton(
                Font font,
                int x,
                int y,
                int width,
                int height,
                Component message,
                ButtonVariant variant,
                Supplier<UiTheme> themeSupplier,
                int customSwatchRgb,
                Runnable onPressAction
        ) {
            super(x, y, width, height, message);
            this.font = font;
            this.variant = variant;
            this.themeSupplier = themeSupplier;
            this.customSwatchRgb = customSwatchRgb;
            this.onPressAction = onPressAction;
        }

        @Override
        public void onPress() {
            if (this.active && this.onPressAction != null) {
                this.onPressAction.run();
            }
        }

        @Override
        public void renderButton(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            UiTheme theme = themeSupplier.get();
            boolean hovered = this.isHoveredOrFocused() && this.active;
            int bg;
            int border;
            int textColor = this.active ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_MUTED;

            if (!this.active && variant != ButtonVariant.TAB_ACTIVE) {
                bg = 0xFF0E1522;
                border = 0xFF1A2538;
            } else {
                switch (variant) {
                    case PRIMARY -> {
                        bg = hovered ? theme.primaryButtonHoverBg() : theme.primaryButtonBg();
                        border = theme.accentArgb();
                    }
                    case DANGER -> {
                        bg = hovered ? UiTheme.DANGER_HOVER : UiTheme.DANGER_BG;
                        border = UiTheme.DANGER_BORDER;
                    }
                    case TAB_ACTIVE -> {
                        bg = 0xFF17253D;
                        border = theme.accentArgb();
                        textColor = theme.accentArgb();
                    }
                    case TAB_INACTIVE -> {
                        bg = hovered ? 0xFF162135 : 0xFF0E1624;
                        border = hovered ? 0xFF334155 : UiTheme.BORDER_SUBTLE;
                        textColor = hovered ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_SECONDARY;
                    }
                    case SUBTLE -> {
                        bg = hovered ? 0xFF1E2D45 : 0xFF131D2F;
                        border = UiTheme.BORDER_SUBTLE;
                        textColor = hovered ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_SECONDARY;
                    }
                    default -> {
                        bg = hovered ? 0xFF21324E : 0xFF18243A;
                        border = hovered ? 0xFF475569 : 0xFF2B3E5E;
                    }
                }
            }

            if (customSwatchRgb >= 0) {
                int rgb = customSwatchRgb & 0x00FFFFFF;
                bg = this.active ? (0xFF000000 | rgb) : 0xFF1E293B;
                border = hovered ? 0xFFFFFFFF : 0xFF0F172A;
            }

            GuiComponent.fill(poseStack, getX(), getY(), getX() + getWidth(), getY() + getHeight(), bg);
            drawOutline(poseStack, getX(), getY(), getWidth(), getHeight(), border);

            if (customSwatchRgb < 0) {
                String label = getMessage().getString();
                int maxW = Math.max(8, getWidth() - 8);
                String clipped = font.width(label) > maxW ? font.plainSubstrByWidth(label, maxW - 4) + ".." : label;
                int textX = getX() + (getWidth() - font.width(clipped)) / 2;
                int textY = getY() + (getHeight() - 8) / 2;
                font.draw(poseStack, clipped, textX, textY, textColor);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
            defaultButtonNarrationText(narration);
        }
    }

    /**
     * Pill toggle switch (emerald green ON, muted slate/red OFF).
     */
    public static final class PillToggleSwitch extends AbstractButton {
        private final Font font;
        private final BooleanSupplier stateSupplier;
        private final Runnable onToggle;
        private final String prefixLabel;

        public PillToggleSwitch(
                Font font,
                int x,
                int y,
                int width,
                int height,
                String prefixLabel,
                BooleanSupplier stateSupplier,
                Runnable onToggle
        ) {
            super(x, y, width, height, Component.literal(prefixLabel == null ? "" : prefixLabel));
            this.font = font;
            this.prefixLabel = prefixLabel;
            this.stateSupplier = stateSupplier;
            this.onToggle = onToggle;
        }

        @Override
        public void onPress() {
            if (this.active && this.onToggle != null) {
                this.onToggle.run();
            }
        }

        @Override
        public void renderButton(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            boolean on = stateSupplier.getAsBoolean();
            boolean hovered = this.isHoveredOrFocused() && this.active;

            int trackBg;
            int trackBorder;
            int textColor;
            if (!this.active) {
                trackBg = 0xFF101826;
                trackBorder = 0xFF1E293B;
                textColor = UiTheme.TEXT_MUTED;
            } else if (on) {
                trackBg = hovered ? 0xFF059669 : 0xFF065F46;
                trackBorder = UiTheme.SUCCESS_ON;
                textColor = 0xFFECFDF5;
            } else {
                trackBg = hovered ? 0xFF282132 : 0xFF1B1D2B;
                trackBorder = hovered ? UiTheme.DANGER_BORDER : UiTheme.DANGER_BG;
                textColor = 0xFFFCA5A5;
            }

            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();

            GuiComponent.fill(poseStack, x, y, x + w, y + h, trackBg);
            drawOutline(poseStack, x, y, w, h, trackBorder);

            int thumbW = 8;
            int thumbH = Math.max(6, h - 6);
            int thumbY = y + (h - thumbH) / 2;
            int thumbX = on ? (x + w - thumbW - 3) : (x + 3);
            int thumbColor = !this.active ? 0xFF475569 : (on ? 0xFF6EE7B7 : 0xFFF87171);
            GuiComponent.fill(poseStack, thumbX, thumbY, thumbX + thumbW, thumbY + thumbH, thumbColor);

            String stateText = (prefixLabel != null && !prefixLabel.isEmpty())
                    ? prefixLabel + ": " + (on ? "ON" : "OFF")
                    : (on ? "ON" : "OFF");
            int textAreaX = on ? (x + 6) : (x + thumbW + 7);
            int textAreaW = w - thumbW - 12;
            int textX = textAreaX + Math.max(0, (textAreaW - font.width(stateText)) / 2);
            int textY = y + (h - 8) / 2;
            font.draw(poseStack, stateText, textX, textY, textColor);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
            defaultButtonNarrationText(narration);
        }
    }
}
