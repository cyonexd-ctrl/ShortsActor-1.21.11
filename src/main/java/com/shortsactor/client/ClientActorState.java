package com.shortsactor.client;

import com.shortsactor.network.SyncActorsPayload;

import java.util.ArrayList;
import java.util.List;

/**
 * Client-side cache of synced fake players and current POV recording status.
 */
public class ClientActorState {

    private static List<SyncActorsPayload.ActorSummary> actors = new ArrayList<>();
    private static String recordingActorName = "";
    private static int recordingTicks = 0;
    private static boolean autoPlayOnStop = true;

    public static void update(SyncActorsPayload payload) {
        actors = new ArrayList<>(payload.actors());
        recordingActorName = payload.recordingActorName();
        recordingTicks = payload.recordingTicks();
        autoPlayOnStop = payload.autoPlayOnStop();
    }

    public static List<SyncActorsPayload.ActorSummary> getActors() {
        return actors;
    }

    public static boolean isRecording() {
        return recordingActorName != null && !recordingActorName.isEmpty();
    }

    public static String getRecordingActorName() {
        return recordingActorName;
    }

    public static int getRecordingTicks() {
        return recordingTicks;
    }

    public static boolean isAutoPlayOnStop() {
        return autoPlayOnStop;
    }

    public static String formatTicks(int ticks) {
        double seconds = ticks / 20.0;
        int mins = (int) (seconds / 60);
        double rem = seconds - (mins * 60);
        return String.format("%02d:%04.1f", mins, rem);
    }
}
