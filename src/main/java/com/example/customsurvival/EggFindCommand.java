package com.example.customsurvival;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

/** /알위치 (관리자): 드래곤 알의 현재 위치를 바로 확인한다. */
public final class EggFindCommand implements CommandExecutor {
    private final EggTracker tracker;

    public EggFindCommand(EggTracker tracker) {
        this.tracker = tracker;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        List<EggTracker.Found> all = new ArrayList<>(tracker.scanLoaded());
        all.addAll(tracker.remembered());
        if (all.isEmpty()) {
            sender.sendMessage(Component.text("드래곤 알을 찾을 수 없습니다. (로드된 곳과 기록된 곳 모두 확인함)", NamedTextColor.RED));
            return true;
        }
        for (EggTracker.Found found : all) {
            sender.sendMessage(Component.text(EggTracker.format(found), NamedTextColor.LIGHT_PURPLE));
        }
        return true;
    }
}
