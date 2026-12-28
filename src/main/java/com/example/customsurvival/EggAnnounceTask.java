package com.example.customsurvival;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;

import java.util.ArrayList;
import java.util.List;

/** 5분마다 드래곤 알의 위치를 (어디에 있든) 전체 채팅으로 알립니다. */
public final class EggAnnounceTask implements Runnable {
    private final EggTracker tracker;

    public EggAnnounceTask(EggTracker tracker) {
        this.tracker = tracker;
    }

    @Override
    public void run() {
        List<EggTracker.Found> all = new ArrayList<>(tracker.scanLoaded());
        all.addAll(tracker.remembered());

        for (EggTracker.Found found : all) {
            Bukkit.broadcast(Component.text(EggTracker.format(found), NamedTextColor.LIGHT_PURPLE));
        }
        tracker.save();
    }
}
