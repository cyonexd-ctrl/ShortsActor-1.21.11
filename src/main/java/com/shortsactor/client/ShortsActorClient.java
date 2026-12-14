package com.shortsactor.client;

import com.shortsactor.client.gui.FakePlayerManagerScreen;
import com.shortsactor.network.ActorActionPayload;
import com.shortsactor.network.OpenGuiPayload;
import com.shortsactor.network.SyncActorsPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Client entrypoint: registers keybinds, HUD recording indicator, and S2C packet handlers.
 */
public class ShortsActorClient implements ClientModInitializer {

    private static final KeyBinding.Category SHORTS_CATEGORY =
            KeyBinding.Category.create(Identifier.of("shortsactor", "main"));

    private static KeyBinding openGuiKey;
    private static KeyBinding stopRecordingKey;
    private static KeyBinding playAllKey;
    private static KeyBinding stopAllKey;

    @Override
    public void onInitializeClient() {
        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.shortsactor.open_gui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                SHORTS_CATEGORY
        ));

        stopRecordingKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.shortsactor.stop_recording",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                SHORTS_CATEGORY
        ));

        playAllKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.shortsactor.play_all",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_P,
                SHORTS_CATEGORY
        ));

        stopAllKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.shortsactor.stop_all",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_O,
                SHORTS_CATEGORY
        ));

        // Receive actor state updates from server
        ClientPlayNetworking.registerGlobalReceiver(SyncActorsPayload.ID, (payload, context) -> {
            context.client().execute(() -> {
                ClientActorState.update(payload);
                if (context.client().currentScreen instanceof FakePlayerManagerScreen screen) {
                    screen.refreshFromSync();
                }
            });
        });

        // Open GUI when triggered by /fp gui
        ClientPlayNetworking.registerGlobalReceiver(OpenGuiPayload.ID, (payload, context) -> {
            context.client().execute(() -> context.client().setScreen(new FakePlayerManagerScreen()));
        });

        // Handle keybind presses
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;

            while (openGuiKey.wasPressed()) {
                ClientPlayNetworking.send(new ActorActionPayload(ActorActionPayload.Action.REQUEST_SYNC, "", false));
                client.setScreen(new FakePlayerManagerScreen());
            }

            while (stopRecordingKey.wasPressed()) {
                if (ClientActorState.isRecording()) {
                    ClientPlayNetworking.send(new ActorActionPayload(ActorActionPayload.Action.STOP_RECORDING, "", false));
                }
            }

            while (playAllKey.wasPressed()) {
                ClientPlayNetworking.send(new ActorActionPayload(ActorActionPayload.Action.PLAY_ALL, "", false));
            }

            while (stopAllKey.wasPressed()) {
                ClientPlayNetworking.send(new ActorActionPayload(ActorActionPayload.Action.STOP_ALL, "", false));
            }
        });

        // Clean, minimal top-center Recording HUD (only shown while actively recording)
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.of("shortsactor", "recording_hud"),
                (context, tickCounter) -> {
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client.player == null || !ClientActorState.isRecording()) return;

                    String text = "§c● REC  §f" + ClientActorState.getRecordingActorName()
                            + "  §7(" + ClientActorState.formatTicks(ClientActorState.getRecordingTicks()) + ")"
                            + "  §8|  §a[K] Stop & Return POV";

                    int textWidth = client.textRenderer.getWidth(text);
                    int screenWidth = client.getWindow().getScaledWidth();
                    int boxW = textWidth + 16;
                    int x = (screenWidth - boxW) / 2;
                    int y = 10;

                    context.fill(x, y, x + boxW, y + 18, 0xCC121216);
                    context.fill(x, y, x + boxW, y + 1, 0xFFE53935);
                    context.drawTextWithShadow(client.textRenderer, text, x + 8, y + 5, 0xFFFFFF);
                }
        );
    }
}
