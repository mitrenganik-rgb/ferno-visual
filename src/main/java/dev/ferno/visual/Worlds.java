package dev.ferno.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.world.level.storage.LevelStorage;
import net.minecraft.world.level.storage.LevelSummary;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Список миров для своего меню. Читается в фоне, чтобы игра не зависала */
public final class Worlds {
    private CompletableFuture<List<LevelSummary>> loading;
    private List<LevelSummary> all;
    public boolean failed;

    public Worlds(MinecraftClient mc) {
        try {
            LevelStorage storage = mc.getLevelStorage();
            loading = storage.loadSummaries(storage.getLevelList());
        } catch (Exception e) {
            failed = true;
            System.err.println("[FERNO] Не прочитались миры: " + e.getMessage());
        }
    }

    /** null, пока список ещё читается */
    public List<LevelSummary> list() {
        if (all == null && loading != null && loading.isDone()) {
            try {
                List<LevelSummary> found = new ArrayList<>(loading.join());
                // недавние сначала
                found.sort(Comparator.comparingLong((LevelSummary w) -> w.getLastPlayed()).reversed());
                all = found;
            } catch (Exception e) {
                failed = true;
                loading = null;
                System.err.println("[FERNO] Не прочитались миры: " + e.getMessage());
            }
        }
        return all;
    }
}
