package org.example.mmo.scoreboard;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.minestom.server.scoreboard.Sidebar;
import net.minestom.server.timer.TaskSchedule;
import org.example.bootstrap.GameContext;
import org.example.data.data_class.PlayerData;
import org.example.mmo.gem.GemDefinition;
import org.example.mmo.gem.GemLoadoutService;
import org.example.mmo.gem.GemRegistry;
import org.example.mmo.group.Group;
import org.example.mmo.group.GroupDialogs;
import org.example.mmo.group.GroupService;
import org.example.mmo.group.ReadyCheck;
import org.example.mmo.npc.NPC;
import org.example.mmo.npc.NpcRegistry;
import org.example.mmo.quest.api.IQuestObjective;
import org.example.mmo.quest.objectives.FetchObjective;
import org.example.mmo.quest.objectives.KillObjective;
import org.example.mmo.quest.objectives.SlayObjective;
import org.example.mmo.quest.registry.QuestRegistry;
import org.example.mmo.quest.structure.Quest;
import org.example.mmo.quest.structure.QuestProgress;
import org.example.mmo.quest.structure.QuestStep;
import org.example.utils.TKit;
import org.example.utils.TextStyles;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player sidebar scoreboard with switchable tabs (Quests / Gems / Group / Hidden). The Gems tab shows
 * equipped gems with live cooldowns; the active tab is refreshed on a shared tick. The tab is
 * cycled by the {@code scoreboard_config} player-menu entry. Tab choice is in-memory (per session).
 */
public final class ScoreboardService {

    private static final int MAX_LINES = 15;

    private static final Map<UUID, Sidebar> SIDEBARS = new ConcurrentHashMap<>();
    private static final Map<UUID, ScoreboardTab> TABS = new ConcurrentHashMap<>();

    private ScoreboardService() {}

    public static void init(EventNode<Event> node) {
        node.addListener(PlayerSpawnEvent.class, e -> apply(e.getPlayer()));
        node.addListener(PlayerDisconnectEvent.class, e -> cleanup(e.getPlayer()));

        MinecraftServer.getSchedulerManager()
                .buildTask(ScoreboardService::tickAll)
                .repeat(TaskSchedule.tick(10))
                .schedule();
    }

    /** Selects a tab directly (used by the scoreboard config panel). */
    public static void setTab(Player player, ScoreboardTab tab) {
        TABS.put(player.getUuid(), tab);
        apply(player);
    }

    public static ScoreboardTab currentTab(Player player) {
        return TABS.getOrDefault(player.getUuid(), ScoreboardTab.QUESTS);
    }

    /** Re-render the active tab now (e.g. on a quest event) without waiting for the periodic tick. */
    public static void refresh(Player player) {
        Sidebar sidebar = SIDEBARS.get(player.getUuid());
        if (sidebar == null) return;
        ScoreboardTab tab = TABS.getOrDefault(player.getUuid(), ScoreboardTab.QUESTS);
        if (tab == ScoreboardTab.HIDDEN) return;
        render(player, sidebar, tab);
    }

    private static void apply(Player player) {
        ScoreboardTab tab = TABS.getOrDefault(player.getUuid(), ScoreboardTab.QUESTS);
        // One persistent Sidebar per session (re-creating a Sidebar after destruction doesn't
        // reliably re-display client-side). addViewer/removeViewer are gated on the viewers Set, so
        // we re-register cleanly on every switch: removeViewer first guarantees the following
        // addViewer actually re-sends objective + lines + display slot.
        Sidebar sidebar = SIDEBARS.computeIfAbsent(player.getUuid(),
                k -> new Sidebar(TextStyles.title("Holyngots")));
        if (tab == ScoreboardTab.HIDDEN) {
            applyLines(sidebar, List.of());   // strip lines for the current viewer
            sidebar.removeViewer(player);     // then destroy the objective client-side
            return;
        }
        sidebar.removeViewer(player);
        sidebar.setTitle(TextStyles.title(tab.label()));
        sidebar.addViewer(player);
        render(player, sidebar, tab);
    }

    private static void cleanup(Player player) {
        Sidebar sidebar = SIDEBARS.remove(player.getUuid());
        if (sidebar != null) sidebar.removeViewer(player);
        TABS.remove(player.getUuid());
    }

    private static void tickAll() {
        SIDEBARS.forEach((uuid, sidebar) -> {
            Player player = MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(uuid);
            if (player == null) return;
            ScoreboardTab tab = TABS.getOrDefault(uuid, ScoreboardTab.QUESTS);
            if (tab == ScoreboardTab.HIDDEN) return;
            render(player, sidebar, tab);
        });
    }

    private static void render(Player player, Sidebar sidebar, ScoreboardTab tab) {
        List<Component> lines = switch (tab) {
            case QUESTS -> questLines(player);
            case GEMS -> gemLines(player);
            case GROUP -> groupLines(player);
            case HIDDEN -> List.of();
        };
        applyLines(sidebar, lines);
    }

    /* ------------------------------------------------------------------ */
    /* line diffing                                                       */
    /* ------------------------------------------------------------------ */
    private static void applyLines(Sidebar sidebar, List<Component> lines) {
        int count = Math.min(lines.size(), MAX_LINES);
        for (int i = 0; i < MAX_LINES; i++) {
            String id = "l" + i;
            if (i < count) {
                Component content = lines.get(i);
                int score = MAX_LINES - i; // higher score = higher on the board
                if (sidebar.getLine(id) == null) {
                    sidebar.createLine(new Sidebar.ScoreboardLine(id, content, score));
                } else {
                    sidebar.updateLineContent(id, content);
                    sidebar.updateLineScore(id, score);
                }
            } else if (sidebar.getLine(id) != null) {
                sidebar.removeLine(id);
            }
        }
    }

    /* ------------------------------------------------------------------ */
    /* GROUP tab                                                          */
    /* ------------------------------------------------------------------ */
    private static List<Component> groupLines(Player player) {
        List<Component> lines = new ArrayList<>();
        Group g = GroupService.groupOf(player);
        if (g == null) {
            lines.add(Component.text("Aucun groupe", NamedTextColor.GRAY));
            lines.add(Component.text("Journal → Groupe", NamedTextColor.DARK_GRAY));
            return lines;
        }
        long now = System.currentTimeMillis();
        for (UUID member : g.members()) {
            if (lines.size() >= MAX_LINES) break;
            lines.add(GroupDialogs.memberLine(player, g, member, now, false));
        }
        ReadyCheck check = g.readyCheck();
        if (check != null && lines.size() < MAX_LINES) {
            long ready = g.onlinePlayers().stream().filter(p -> check.answer(p.getUuid()) == ReadyCheck.Answer.PRET).count();
            lines.add(Component.text("Appel : " + ready + "/" + g.onlinePlayers().size() + " prêts · " + check.secondsLeft(now) + " s", NamedTextColor.GOLD));
        }
        return lines;
    }

    /* ------------------------------------------------------------------ */
    /* GEMS tab                                                           */
    /* ------------------------------------------------------------------ */
    private static List<Component> gemLines(Player player) {
        List<Component> lines = new ArrayList<>();
        for (int slot = 0; slot < GemLoadoutService.SLOT_COUNT && lines.size() < MAX_LINES; slot++) {
            String gemId = GemLoadoutService.equippedGemId(player, slot);
            if (gemId == null) continue;
            GemDefinition def = GemRegistry.byId(gemId);
            String name = GemRegistry.shortName(gemId);

            Component prefix = Component.text("• " + name + " ", NamedTextColor.WHITE);
            if (def != null && def.isActive()) {
                int key = GemLoadoutService.hotbarKeyFor(player, slot);
                long cd = GemLoadoutService.cooldownRemainingMs(player, gemId);
                Component state = cd > 0
                        ? Component.text(seconds(cd) + "s", NamedTextColor.RED)
                        : Component.text("prêt", NamedTextColor.GREEN);
                lines.add(Component.text("• " + name + " [" + key + "] ", NamedTextColor.WHITE).append(state));
            } else if (def != null && def.isTriggeredPassive()) {
                long cd = GemLoadoutService.cooldownRemainingMs(player, gemId);
                Component state = cd > 0
                        ? Component.text("⟳ " + seconds(cd) + "s", NamedTextColor.GOLD)
                        : Component.text("réactif", NamedTextColor.AQUA);
                lines.add(prefix.append(state));
            } else {
                lines.add(prefix.append(Component.text("passif", NamedTextColor.DARK_AQUA)));
            }
        }
        if (lines.isEmpty()) {
            lines.add(Component.text("Aucun Cercle équipé", NamedTextColor.GRAY));
            lines.add(Component.text("Menu joueur → Cercles", NamedTextColor.DARK_GRAY));
        }
        return lines;
    }

    private static String seconds(long ms) {
        return String.format(Locale.US, "%.1f", ms / 1000.0);
    }

    /* ------------------------------------------------------------------ */
    /* QUESTS tab                                                         */
    /* ------------------------------------------------------------------ */
    private static List<Component> questLines(Player player) {
        List<Component> lines = new ArrayList<>();
        PlayerData data = GameContext.get().playerDataService().get(player);
        if (data == null || data.quests.isEmpty()) {
            lines.add(Component.text("Aucune quête active", NamedTextColor.GRAY));
            return lines;
        }
        for (QuestProgress progress : data.quests) {
            if (lines.size() >= MAX_LINES) break;
            Quest quest = QuestRegistry.byId(progress.questId);
            if (quest == null) continue;
            lines.add(Component.text("✦ " + TKit.extractPlainText(quest.name), NamedTextColor.GOLD));

            if (progress.stepIndex >= quest.steps.size()) {
                lines.add(Component.text("  Terminée", NamedTextColor.GREEN));
                continue;
            }
            QuestStep step = quest.steps.get(progress.stepIndex);
            if (step.objectives.isEmpty() && step.endNpc != null && !step.endNpc.isEmpty()) {
                NPC npc = NpcRegistry.byId(step.endNpc);
                String npcName = npc != null ? TKit.extractPlainText(npc.name()) : "???";
                lines.add(Component.text("  Parler à " + npcName, NamedTextColor.GRAY));
            } else {
                for (IQuestObjective obj : step.objectives) {
                    if (lines.size() >= MAX_LINES) break;
                    boolean done = progress.isObjectiveCompleted(obj);
                    lines.add(objectiveLine(obj, progress, data, player, done));
                }
            }
        }
        return lines;
    }

    private static Component objectiveLine(IQuestObjective obj, QuestProgress progress,
                                           PlayerData data, Player player, boolean done) {
        String progressText = "";
        if (obj instanceof KillObjective k) {
            progressText = String.format(" %d/%d", data.getQuestCounter(k.getProgressId()), k.getCount());
        } else if (obj instanceof SlayObjective s) {
            progressText = String.format(" %d/%d", data.getQuestCounter(s.getProgressId()), s.getCount());
        } else if (obj instanceof FetchObjective f) {
            int amount = TKit.countItems(player, f.getItemToFetch().toItemStack());
            progressText = String.format(" %d/%d", amount, f.getRequiredAmount());
        }
        NamedTextColor color = done ? NamedTextColor.GREEN : NamedTextColor.GRAY;
        return Component.text("  " + TKit.extractPlainText(obj.getDescription()) + progressText, color);
    }
}
