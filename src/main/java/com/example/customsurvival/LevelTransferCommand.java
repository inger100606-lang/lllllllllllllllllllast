package com.example.customsurvival;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * /레벨 <닉네임> <레벨>: 내 레벨을 넘긴 만큼 낮추고, 내가 잃은 레벨 구간의 "1레벨 경험치량"(레벨 하나를 올리는 데 필요한 경험치)을
 * 그 수만큼 합쳐서 상대에게 경험치로 준다. 상대의 레벨이 몇 올라가는지는 상대의 레벨대에 따라 달라진다.
 * 관리자(우회 권한)는 내 레벨이 모자라도, 내 레벨이 깎이지 않고, 자기 자신에게도 줄 수 있다.
 */
public final class LevelTransferCommand implements CommandExecutor {
    private static final String BYPASS = "customsurvival.bypass";

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player from)) {
            sender.sendMessage("플레이어만 사용할 수 있습니다.");
            return true;
        }
        if (args.length < 2) {
            from.sendMessage(Component.text("사용법: /레벨 <플레이어 닉네임> <넘길 레벨>", NamedTextColor.YELLOW));
            return true;
        }
        boolean admin = from.hasPermission(BYPASS);
        Player to = Bukkit.getPlayerExact(args[0]);
        if (to == null) {
            from.sendMessage(Component.text("접속 중인 플레이어에게만 줄 수 있습니다.", NamedTextColor.RED));
            return true;
        }
        if (to.equals(from) && !admin) {
            from.sendMessage(Component.text("자기 자신에게는 줄 수 없습니다.", NamedTextColor.RED));
            return true;
        }
        int amount;
        try {
            amount = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            from.sendMessage(Component.text("레벨은 숫자로 입력하세요.", NamedTextColor.RED));
            return true;
        }
        if (amount <= 0) {
            from.sendMessage(Component.text("1 이상의 레벨을 입력하세요.", NamedTextColor.RED));
            return true;
        }
        if (!admin && from.getLevel() < amount) {
            from.sendMessage(Component.text("레벨이 부족합니다. (현재 " + from.getLevel() + "레벨)", NamedTextColor.RED));
            return true;
        }

        if (admin) {
            // 내 레벨은 깎지 않고, 내 레벨(또는 넘길 레벨 중 큰 쪽)대 기준의 경험치만 상대에게 준다.
            int base = Math.max(from.getLevel(), amount);
            int xp = XpListener.totalXpForLevel(base) - XpListener.totalXpForLevel(base - amount);
            to.giveExp(xp);
            from.sendMessage(Component.text("(관리자) " + to.getName() + " 님에게 " + amount + "레벨(경험치 " + xp
                    + ")을 주었습니다. 내 레벨은 깎이지 않았습니다.", NamedTextColor.GREEN));
            if (!to.equals(from)) {
                to.sendMessage(Component.text(from.getName() + " 님에게서 경험치 " + xp + "을 받았습니다. (현재 레벨: "
                        + to.getLevel() + ")", NamedTextColor.GREEN));
            }
            return true;
        }

        // 보내는 사람이 잃는 레벨 구간의 경험치량 (예: 30레벨에서 1레벨을 주면 29->30 구간의 경험치)
        int xp = XpListener.totalXpForLevel(from.getLevel()) - XpListener.totalXpForLevel(from.getLevel() - amount);

        from.giveExpLevels(-amount);
        to.giveExp(xp);
        from.sendMessage(Component.text(to.getName() + " 님에게 " + amount + "레벨(경험치 " + xp + ")을 넘겼습니다. (남은 레벨: "
                + from.getLevel() + ")", NamedTextColor.GREEN));
        to.sendMessage(Component.text(from.getName() + " 님에게서 경험치 " + xp + "을 받았습니다. (현재 레벨: "
                + to.getLevel() + ")", NamedTextColor.GREEN));
        return true;
    }
}
