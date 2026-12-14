package com.shortsactor.client.gui;

import com.shortsactor.client.ClientActorState;
import com.shortsactor.network.ActorActionPayload;
import com.shortsactor.network.SyncActorsPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.List;

/**
 * Clean, responsive GUI studio for managing fake players, starting POV recording,
 * and controlling playback for Minecraft Shorts.
 */
public class FakePlayerManagerScreen extends Screen {

    private static final int PANEL_WIDTH = 420;
    private static final int PANEL_HEIGHT = 256;
    private static final int ROW_HEIGHT = 26;
    private static final int MAX_VISIBLE_ROWS = 5;

    private TextFieldWidget nameInput;
    private String lastSavedInput = "";
    private int scrollOffset = 0;

    private int panelLeft;
    private int panelTop;

    public FakePlayerManagerScreen() {
        super(Text.literal("ShortsActor — Fake Player Studio"));
    }

    @Override
    protected void init() {
        super.init();
        rebuildWidgets();
    }

    public void refreshFromSync() {
        if (this.nameInput != null) {
            this.lastSavedInput = this.nameInput.getText();
        }
        this.clearChildren();
        this.rebuildWidgets();
    }

    private void rebuildWidgets() {
        this.panelLeft = (this.width - PANEL_WIDTH) / 2;
        this.panelTop = (this.height - PANEL_HEIGHT) / 2;

        // Top Spawn Bar
        this.nameInput = new TextFieldWidget(
                this.textRenderer,
                panelLeft + 14,
                panelTop + 32,
                160,
                20,
                Text.literal("Actor Name")
        );
        this.nameInput.setMaxLength(16);
        this.nameInput.setPlaceholder(Text.literal("Actor name (e.g. Alex)"));
        this.nameInput.setText(lastSavedInput);
        this.addDrawableChild(this.nameInput);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("+ Spawn Here"), btn -> {
            String name = this.nameInput.getText().trim();
            if (name.isEmpty()) {
                name = "Actor" + (ClientActorState.getActors().size() + 1);
            }
            sendAction(ActorActionPayload.Action.SPAWN, name, false);
            this.nameInput.setText("");
            this.lastSavedInput = "";
        }).dimensions(panelLeft + 180, panelTop + 32, 92, 20).build());

        boolean autoPlay = ClientActorState.isAutoPlayOnStop();
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Auto-Play: " + (autoPlay ? "§aON" : "§cOFF")),
                btn -> sendAction(ActorActionPayload.Action.SET_AUTO_PLAY, "", !autoPlay)
        ).dimensions(panelLeft + 278, panelTop + 32, 128, 20).build());

        // Scrollable Actor Rows
        List<SyncActorsPayload.ActorSummary> actors = ClientActorState.getActors();
        int maxScroll = Math.max(0, actors.size() - MAX_VISIBLE_ROWS);
        if (scrollOffset > maxScroll) scrollOffset = maxScroll;
        if (scrollOffset < 0) scrollOffset = 0;

        int listTop = panelTop + 64;
        int visibleCount = Math.min(MAX_VISIBLE_ROWS, actors.size() - scrollOffset);

        for (int i = 0; i < visibleCount; i++) {
            SyncActorsPayload.ActorSummary actor = actors.get(scrollOffset + i);
            int rowY = listTop + i * (ROW_HEIGHT + 4);
            boolean isRecordingThis = ClientActorState.isRecording()
                    && ClientActorState.getRecordingActorName().equalsIgnoreCase(actor.name());

            int btnX = panelLeft + 168;

            // Record POV / Stop REC button
            if (isRecordingThis) {
                this.addDrawableChild(ButtonWidget.builder(Text.literal("§c■ Stop REC"), btn -> {
                    sendAction(ActorActionPayload.Action.STOP_RECORDING, actor.name(), false);
                    this.close();
                }).dimensions(btnX, rowY + 3, 74, 20).build());
            } else {
                ButtonWidget recBtn = ButtonWidget.builder(Text.literal("§c● REC POV"), btn -> {
                    sendAction(ActorActionPayload.Action.START_RECORDING, actor.name(), false);
                    this.close();
                }).dimensions(btnX, rowY + 3, 74, 20).build();
                recBtn.active = !ClientActorState.isRecording();
                this.addDrawableChild(recBtn);
            }

            // Play / Stop button
            if (actor.playing()) {
                this.addDrawableChild(ButtonWidget.builder(Text.literal("■ Stop"), btn ->
                        sendAction(ActorActionPayload.Action.STOP, actor.name(), false)
                ).dimensions(btnX + 78, rowY + 3, 46, 20).build());
            } else {
                ButtonWidget playBtn = ButtonWidget.builder(Text.literal("§a▶ Play"), btn ->
                        sendAction(ActorActionPayload.Action.PLAY, actor.name(), false)
                ).dimensions(btnX + 78, rowY + 3, 46, 20).build();
                playBtn.active = actor.frameCount() > 0 && !ClientActorState.isRecording();
                this.addDrawableChild(playBtn);
            }

            // Loop toggle
            this.addDrawableChild(ButtonWidget.builder(
                    Text.literal(actor.looping() ? "§b⟳" : "§7⟳"),
                    btn -> sendAction(ActorActionPayload.Action.TOGGLE_LOOP, actor.name(), false)
            ).dimensions(btnX + 128, rowY + 3, 24, 20).build());

            // Teleport Here
            this.addDrawableChild(ButtonWidget.builder(Text.literal("TP"), btn ->
                    sendAction(ActorActionPayload.Action.TELEPORT_HERE, actor.name(), false)
            ).dimensions(btnX + 156, rowY + 3, 28, 20).build());

            // Remove
            this.addDrawableChild(ButtonWidget.builder(Text.literal("§c✕"), btn ->
                    sendAction(ActorActionPayload.Action.REMOVE, actor.name(), false)
            ).dimensions(btnX + 188, rowY + 3, 24, 20).build());
        }

        // Bottom Global Controls
        int bottomY = panelTop + PANEL_HEIGHT - 30;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("§a▶ Play All"), btn -> {
            sendAction(ActorActionPayload.Action.PLAY_ALL, "", false);
            this.close();
        }).dimensions(panelLeft + 14, bottomY, 86, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("■ Stop All"), btn ->
                sendAction(ActorActionPayload.Action.STOP_ALL, "", false)
        ).dimensions(panelLeft + 106, bottomY, 86, 20).build());

        if (ClientActorState.isRecording()) {
            this.addDrawableChild(ButtonWidget.builder(Text.literal("§c■ Stop Recording (Return POV)"), btn -> {
                sendAction(ActorActionPayload.Action.STOP_RECORDING, "", false);
                this.close();
            }).dimensions(panelLeft + 198, bottomY, 146, 20).build());
        }

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Close"), btn -> this.close())
                .dimensions(panelLeft + PANEL_WIDTH - 68, bottomY, 54, 20).build());
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);

        // Main dark studio card
        context.fill(panelLeft, panelTop, panelLeft + PANEL_WIDTH, panelTop + PANEL_HEIGHT, 0xD914161D);
        // Subtle 1px border
        context.fill(panelLeft, panelTop, panelLeft + PANEL_WIDTH, panelTop + 1, 0xFF3A4154);
        context.fill(panelLeft, panelTop + PANEL_HEIGHT - 1, panelLeft + PANEL_WIDTH, panelTop + PANEL_HEIGHT, 0xFF3A4154);
        context.fill(panelLeft, panelTop, panelLeft + 1, panelTop + PANEL_HEIGHT, 0xFF3A4154);
        context.fill(panelLeft + PANEL_WIDTH - 1, panelTop, panelLeft + PANEL_WIDTH, panelTop + PANEL_HEIGHT, 0xFF3A4154);

        // Row backgrounds
        List<SyncActorsPayload.ActorSummary> actors = ClientActorState.getActors();
        int listTop = panelTop + 64;
        int visibleCount = Math.min(MAX_VISIBLE_ROWS, Math.max(0, actors.size() - scrollOffset));
        for (int i = 0; i < visibleCount; i++) {
            int rowY = listTop + i * (ROW_HEIGHT + 4);
            context.fill(panelLeft + 14, rowY, panelLeft + PANEL_WIDTH - 14, rowY + ROW_HEIGHT, 0x99222633);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);

        // Header title
        context.drawTextWithShadow(this.textRenderer, "§lShortsActor §r§7— Fake Player Studio", panelLeft + 14, panelTop + 12, 0xFFFFFF);

        String countText = "§7Actors: §f" + ClientActorState.getActors().size();
        int countWidth = this.textRenderer.getWidth(countText);
        context.drawTextWithShadow(this.textRenderer, countText, panelLeft + PANEL_WIDTH - 14 - countWidth, panelTop + 12, 0xAAAAAA);

        List<SyncActorsPayload.ActorSummary> actors = ClientActorState.getActors();
        int listTop = panelTop + 64;

        if (actors.isEmpty()) {
            String emptyMsg = "No fake players yet. Enter a name above and click '+ Spawn Here'!";
            int msgWidth = this.textRenderer.getWidth(emptyMsg);
            context.drawTextWithShadow(this.textRenderer, emptyMsg, panelLeft + (PANEL_WIDTH - msgWidth) / 2, listTop + 56, 0x8A93A8);
        } else {
            int visibleCount = Math.min(MAX_VISIBLE_ROWS, actors.size() - scrollOffset);
            for (int i = 0; i < visibleCount; i++) {
                SyncActorsPayload.ActorSummary actor = actors.get(scrollOffset + i);
                int rowY = listTop + i * (ROW_HEIGHT + 4);

                boolean isRec = ClientActorState.isRecording()
                        && ClientActorState.getRecordingActorName().equalsIgnoreCase(actor.name());

                String statusBadge;
                if (isRec) {
                    statusBadge = "§c● REC";
                } else if (actor.playing() && actor.looping()) {
                    statusBadge = "§b⟳ LOOP";
                } else if (actor.playing()) {
                    statusBadge = "§a▶ PLAY";
                } else {
                    statusBadge = "§7■ IDLE";
                }

                context.drawTextWithShadow(this.textRenderer, "§f" + actor.name(), panelLeft + 20, rowY + 4, 0xFFFFFF);
                String sub = statusBadge + " §8| §7" + ClientActorState.formatTicks(actor.frameCount());
                context.drawTextWithShadow(this.textRenderer, sub, panelLeft + 20, rowY + 14, 0xCCCCCC);
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        List<SyncActorsPayload.ActorSummary> actors = ClientActorState.getActors();
        int maxScroll = Math.max(0, actors.size() - MAX_VISIBLE_ROWS);
        if (maxScroll > 0) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) Math.signum(verticalAmount)));
            refreshFromSync();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void sendAction(ActorActionPayload.Action action, String name, boolean flag) {
        ClientPlayNetworking.send(new ActorActionPayload(action, name, flag));
    }
}
