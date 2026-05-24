package org.example.mmo.player.menu.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.component.DataComponents;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import org.example.bootstrap.GameContext;
import org.example.data.data_class.PlayerData;
import org.example.mmo.npc.NPC;
import org.example.mmo.npc.NpcRegistry;
import org.example.mmo.quest.api.IQuestObjective;
import org.example.mmo.quest.objectives.FetchObjective;
import org.example.mmo.quest.objectives.KillObjective;
import org.example.mmo.quest.objectives.LocationObjective;
import org.example.mmo.quest.objectives.SlayObjective;
import org.example.mmo.quest.registry.QuestRegistry;
import org.example.mmo.quest.structure.Quest;
import org.example.mmo.quest.structure.QuestProgress;
import org.example.mmo.quest.structure.QuestStep;
import org.example.utils.TKit;
import org.example.utils.TextStyles;

import java.util.ArrayList;
import java.util.List;

public final class ActiveQuestsGui {

    private static final ItemStack FILLER = ItemStack.of(Material.GRAY_STAINED_GLASS_PANE)
            .withCustomName(Component.empty());

    private ActiveQuestsGui() {}

    public static void open(Player player) {
        PlayerData data = GameContext.get().playerDataService().get(player);
        Inventory inv = new Inventory(InventoryType.CHEST_3_ROW,
                TextStyles.titleInv("Quêtes actives"));

        int slot = 0;
        if (data != null) {
            for (QuestProgress progress : data.quests) {
                Quest quest = QuestRegistry.byId(progress.questId);
                if (quest == null) continue;
                if (slot >= inv.getSize()) break;
                inv.setItemStack(slot++, buildQuestStack(quest, progress, player, data));
            }
        }

        if (slot == 0) {
            ItemStack none = ItemStack.of(Material.BARRIER)
                    .withCustomName(TextStyles.dangerInv("Aucune quête active")
                            .decoration(TextDecoration.ITALIC, false));
            inv.setItemStack(13, none);
        }

        for (int i = 0; i < inv.getSize(); i++) {
            if (inv.getItemStack(i).isAir()) inv.setItemStack(i, FILLER);
        }

        inv.eventNode().addListener(InventoryPreClickEvent.class, e -> e.setCancelled(true));
        player.openInventory(inv);
    }

    private static ItemStack buildQuestStack(Quest quest, QuestProgress progress, Player player, PlayerData data) {
        List<Component> lore = new ArrayList<>();

        if (progress.stepIndex < quest.steps.size()) {
            QuestStep step = quest.steps.get(progress.stepIndex);

            if (step.objectives.isEmpty() && step.endNpc != null && !step.endNpc.isEmpty()) {
                NPC endNpc = NpcRegistry.byId(step.endNpc);
                String npcName = endNpc != null ? TKit.extractPlainText(endNpc.name()) : "???";
                lore.add(Component.text("- Parler à " + npcName, NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false));
            } else {
                boolean allDone = true;
                for (IQuestObjective obj : step.objectives) {
                    boolean done = progress.isObjectiveCompleted(obj);
                    if (!done) allDone = false;
                    lore.add(describeObjective(obj, progress, data, player, done));
                }
                if (allDone && step.endNpc != null && !step.endNpc.isEmpty()) {
                    NPC endNpc = NpcRegistry.byId(step.endNpc);
                    if (endNpc != null) {
                        lore.add(Component.text("→ Retournez voir ", NamedTextColor.YELLOW)
                                .decoration(TextDecoration.ITALIC, false)
                                .append(endNpc.name()));
                    }
                }
            }
        } else {
            lore.add(Component.text("Quête terminée", NamedTextColor.GREEN)
                    .decoration(TextDecoration.ITALIC, false));
        }

        return ItemStack.of(Material.WRITTEN_BOOK)
                .withCustomName(TextStyles.titleInv(TKit.extractPlainText(quest.name))
                        .decoration(TextDecoration.ITALIC, false))
                .with(DataComponents.LORE, lore);
    }

    private static Component describeObjective(IQuestObjective obj, QuestProgress progress,
                                               PlayerData data, Player player, boolean completed) {
        String progressText = "";
        if (obj instanceof KillObjective k) {
            progressText = String.format(" %d/%d", data.getQuestCounter(k.getProgressId()), k.getCount());
        } else if (obj instanceof SlayObjective s) {
            progressText = String.format(" %d/%d", data.getQuestCounter(s.getProgressId()), s.getCount());
        } else if (obj instanceof LocationObjective l) {
            Pos t = l.getCenter();
            progressText = String.format(" (%d, %d, %d)", t.blockX(), t.blockY(), t.blockZ());
        } else if (obj instanceof FetchObjective f) {
            int amount = TKit.countItems(player, f.getItemToFetch().toItemStack());
            progressText = String.format(" %d/%d", amount, f.getRequiredAmount());
        }
        NamedTextColor color = completed ? NamedTextColor.GREEN : NamedTextColor.GRAY;
        return Component.text("- " + TKit.extractPlainText(obj.getDescription()) + progressText, color)
                .decoration(TextDecoration.ITALIC, false);
    }
}
