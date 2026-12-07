package dev.tasseee.pearlpreview;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Small client settings screen, opened with the configurable Pearl Preview key.
 */
public final class PearlPreviewConfigScreen extends Screen {
    private static final int BUTTON_WIDTH = 230;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 23;

    private final Screen parent;

    private Button modeButton;
    private Button countdownButton;
    private Button trajectoryButton;
    private Button heldPreviewButton;
    private Button ownPearlsButton;
    private Button otherPearlsButton;
    private Button arrivalEffectButton;
    private Button totemRefillButton;

    public PearlPreviewConfigScreen(Screen parent) {
        super(Component.translatable("screen.pearlpreview.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int left = (this.width - BUTTON_WIDTH) / 2;
        int top = Math.max(34, this.height / 2 - 105);

        modeButton = addRenderableWidget(makeButton(left, top, modeLabel(),
                button -> {
                    PearlPreviewConfig.cyclePreviewMode();
                    refreshLabels();
                }));
        countdownButton = addRenderableWidget(makeButton(left, top + BUTTON_GAP, toggleLabel(
                "screen.pearlpreview.countdown", PearlPreviewConfig.isCountdownEnabled()),
                button -> {
                    PearlPreviewConfig.setCountdownEnabled(!PearlPreviewConfig.isCountdownEnabled());
                    refreshLabels();
                }));
        trajectoryButton = addRenderableWidget(makeButton(left, top + BUTTON_GAP * 2, toggleLabel(
                "screen.pearlpreview.trajectory", PearlPreviewConfig.isTrajectoryEnabled()),
                button -> {
                    PearlPreviewConfig.setTrajectoryEnabled(!PearlPreviewConfig.isTrajectoryEnabled());
                    refreshLabels();
                }));
        heldPreviewButton = addRenderableWidget(makeButton(left, top + BUTTON_GAP * 3, toggleLabel(
                "screen.pearlpreview.held", PearlPreviewConfig.isHeldPreviewEnabled()),
                button -> {
                    PearlPreviewConfig.setHeldPreviewEnabled(!PearlPreviewConfig.isHeldPreviewEnabled());
                    refreshLabels();
                }));
        ownPearlsButton = addRenderableWidget(makeButton(left, top + BUTTON_GAP * 4, toggleLabel(
                "screen.pearlpreview.own", PearlPreviewConfig.isOwnPearlsEnabled()),
                button -> {
                    PearlPreviewConfig.setOwnPearlsEnabled(!PearlPreviewConfig.isOwnPearlsEnabled());
                    refreshLabels();
                }));
        otherPearlsButton = addRenderableWidget(makeButton(left, top + BUTTON_GAP * 5, toggleLabel(
                "screen.pearlpreview.others", PearlPreviewConfig.isOtherPearlsEnabled()),
                button -> {
                    PearlPreviewConfig.setOtherPearlsEnabled(!PearlPreviewConfig.isOtherPearlsEnabled());
                    refreshLabels();
                }));
        arrivalEffectButton = addRenderableWidget(makeButton(left, top + BUTTON_GAP * 6, toggleLabel(
                "screen.pearlpreview.arrival", PearlPreviewConfig.isArrivalEffectEnabled()),
                button -> {
                    PearlPreviewConfig.setArrivalEffectEnabled(!PearlPreviewConfig.isArrivalEffectEnabled());
                    refreshLabels();
                }));
        totemRefillButton = addRenderableWidget(makeButton(left, top + BUTTON_GAP * 7, toggleLabel(
                "screen.pearlpreview.totem-refill", PearlPreviewConfig.isTotemRefillEnabled()),
                button -> {
                    PearlPreviewConfig.setTotemRefillEnabled(!PearlPreviewConfig.isTotemRefillEnabled());
                    refreshLabels();
                }));

        addRenderableWidget(Button.builder(
                Component.translatable("screen.pearlpreview.done"),
                button -> onClose()
        ).bounds(left, top + BUTTON_GAP * 8, BUTTON_WIDTH, BUTTON_HEIGHT).build());
    }

    private Button makeButton(int x, int y, Component label, Button.OnPress action) {
        return Button.builder(label, action)
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build();
    }

    private Component modeLabel() {
        return Component.translatable(
                "screen.pearlpreview.mode",
                Component.translatable("screen.pearlpreview.mode." + PearlPreviewConfig.getPreviewModeKey())
        );
    }

    private Component toggleLabel(String key, boolean enabled) {
        return Component.translatable(
                key,
                Component.translatable(enabled ? "options.on" : "options.off")
        );
    }

    private void refreshLabels() {
        modeButton.setMessage(modeLabel());
        countdownButton.setMessage(toggleLabel(
                "screen.pearlpreview.countdown", PearlPreviewConfig.isCountdownEnabled()));
        trajectoryButton.setMessage(toggleLabel(
                "screen.pearlpreview.trajectory", PearlPreviewConfig.isTrajectoryEnabled()));
        heldPreviewButton.setMessage(toggleLabel(
                "screen.pearlpreview.held", PearlPreviewConfig.isHeldPreviewEnabled()));
        ownPearlsButton.setMessage(toggleLabel(
                "screen.pearlpreview.own", PearlPreviewConfig.isOwnPearlsEnabled()));
        otherPearlsButton.setMessage(toggleLabel(
                "screen.pearlpreview.others", PearlPreviewConfig.isOtherPearlsEnabled()));
        arrivalEffectButton.setMessage(toggleLabel(
                "screen.pearlpreview.arrival", PearlPreviewConfig.isArrivalEffectEnabled()));
        totemRefillButton.setMessage(toggleLabel(
                "screen.pearlpreview.totem-refill", PearlPreviewConfig.isTotemRefillEnabled()));
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
