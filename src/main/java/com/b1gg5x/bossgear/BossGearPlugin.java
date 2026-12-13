package com.b1gg5x.bossgear;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.StatChanged;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.Text;

@Slf4j
@PluginDescriptor(
	name = "Boss Gear Lookup",
	description = "Look up recommended gear, inventory setups and minimum requirements for bosses, from the OSRS Wiki",
	tags = {"boss", "gear", "inventory", "setup", "requirements", "ironman", "wiki", "pvm"}
)
public class BossGearPlugin extends Plugin
{
	private static final Map<String, String> NPC_ALIASES = new HashMap<>();

	static
	{
		for (String n : new String[]{"dagannoth rex", "dagannoth prime", "dagannoth supreme"})
		{
			NPC_ALIASES.put(n, "Dagannoth Kings");
		}
		for (String n : new String[]{"ahrim the blighted", "dharok the wretched", "guthan the infested",
			"karil the tainted", "torag the corrupted", "verac the defiled"})
		{
			NPC_ALIASES.put(n, "Barrows");
		}
		NPC_ALIASES.put("tztok-jad", "TzHaar Fight Cave");
		NPC_ALIASES.put("tzkal-zuk", "Inferno");
		NPC_ALIASES.put("great olm", "Chambers of Xeric");
		NPC_ALIASES.put("verzik vitur", "Theatre of Blood");
		NPC_ALIASES.put("tumeken's warden", "Tombs of Amascut");
		NPC_ALIASES.put("elidinis' warden", "Tombs of Amascut");
		NPC_ALIASES.put("sol heredit", "Fortis Colosseum");
		NPC_ALIASES.put("dusk", "Grotesque Guardians");
		NPC_ALIASES.put("dawn", "Grotesque Guardians");
		NPC_ALIASES.put("branda the fire queen", "Royal Titans");
		NPC_ALIASES.put("eldric the ice king", "Royal Titans");
	}

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private Gson gson;

	@Inject
	private BossGearConfig config;

	private BossGearPanel panel;
	private NavigationButton navButton;
	private final Map<String, BossData.Boss> byName = new HashMap<>();
	private List<Quest> questsLongestFirst;
	private final Map<Quest, Pattern> questPatterns = new HashMap<>();

	@Provides
	BossGearConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(BossGearConfig.class);
	}

	@Override
	protected void startUp() throws Exception
	{
		List<BossData.Boss> bosses = BossData.load(gson);
		byName.clear();
		for (BossData.Boss b : bosses)
		{
			byName.put(b.getName().toLowerCase(), b);
		}

		questsLongestFirst = new ArrayList<>(Arrays.asList(Quest.values()));
		questsLongestFirst.sort(Comparator.comparingInt((Quest q) -> q.getName().length()).reversed());
		for (Quest q : questsLongestFirst)
		{
			questPatterns.put(q, Pattern.compile("(?<![\\w'])" + Pattern.quote(q.getName()) + "(?![\\w'])", Pattern.CASE_INSENSITIVE));
		}

		panel = new BossGearPanel(this, config, bosses);
		navButton = NavigationButton.builder()
			.tooltip("Boss Gear Lookup")
			.icon(createIcon())
			.priority(7)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);
		log.debug("Boss Gear Lookup loaded {} bosses", bosses.size());
	}

	@Override
	protected void shutDown()
	{
		clientToolbar.removeNavigation(navButton);
		navButton = null;
		panel = null;
		byName.clear();
		questPatterns.clear();
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGGED_IN || event.getGameState() == GameState.LOGIN_SCREEN)
		{
			refreshStatus();
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		BossGearPanel p = panel;
		if (p != null && p.getCurrentBoss() != null && event.getLevel() != p.getShownLevel(event.getSkill().getName()))
		{
			refreshStatus();
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (BossGearConfig.GROUP.equals(event.getGroup()) && panel != null)
		{
			SwingUtilities.invokeLater(panel::rerender);
		}
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		if (!config.npcMenuEntry())
		{
			return;
		}
		MenuEntry entry = event.getMenuEntry();
		if (entry.getType() != MenuAction.EXAMINE_NPC)
		{
			return;
		}
		NPC npc = entry.getNpc();
		if (npc == null || npc.getName() == null)
		{
			return;
		}
		BossData.Boss boss = bossForNpc(Text.removeTags(npc.getName()));
		if (boss == null)
		{
			return;
		}
		client.getMenu().createMenuEntry(-1)
			.setOption("Gear lookup")
			.setTarget(event.getTarget())
			.setType(MenuAction.RUNELITE)
			.onClick(e -> SwingUtilities.invokeLater(() ->
			{
				if (panel != null && navButton != null)
				{
					panel.showBoss(boss);
					clientToolbar.openPanel(navButton);
				}
			}));
	}

	BossData.Boss bossForNpc(String npcName)
	{
		String key = npcName.toLowerCase().trim();
		BossData.Boss b = byName.get(key);
		if (b == null && NPC_ALIASES.containsKey(key))
		{
			b = byName.get(NPC_ALIASES.get(key).toLowerCase());
		}
		return b;
	}

	/**
	 * Quests named in a requirement line, longest names first so "Dragon Slayer II" is not read as "Dragon Slayer I".
	 */
	List<Quest> questsIn(String line)
	{
		List<Quest> found = new ArrayList<>();
		if (questsLongestFirst == null)
		{
			return found;
		}
		String rest = line;
		for (Quest q : questsLongestFirst)
		{
			java.util.regex.Matcher m = questPatterns.get(q).matcher(rest);
			if (m.find())
			{
				found.add(q);
				rest = rest.substring(0, m.start()) + " " + rest.substring(m.end());
			}
		}
		return found;
	}

	/**
	 * Reads the player's levels and the quest states this boss needs on the client thread, then hands them to the panel.
	 */
	void refreshStatus()
	{
		BossGearPanel p = panel;
		if (p == null)
		{
			return;
		}
		BossData.Boss boss = p.getCurrentBoss();
		if (boss == null)
		{
			return;
		}
		clientThread.invokeLater(() ->
		{
			boolean loggedIn = client.getGameState() == GameState.LOGGED_IN;
			Map<String, Integer> levels = new HashMap<>();
			Map<Quest, QuestState> quests = new LinkedHashMap<>();
			if (loggedIn)
			{
				for (BossData.SkillLevel s : boss.getSkills())
				{
					Skill skill = skillByName(s.getSkill());
					if (skill != null)
					{
						levels.put(s.getSkill(), client.getRealSkillLevel(skill));
					}
				}
				for (String line : boss.getRequirements())
				{
					for (Quest q : questsIn(line))
					{
						quests.put(q, q.getState(client));
					}
				}
			}
			SwingUtilities.invokeLater(() ->
			{
				if (panel != null)
				{
					panel.applyStatus(boss, loggedIn, levels, quests);
				}
			});
		});
	}

	private static Skill skillByName(String name)
	{
		for (Skill s : Skill.values())
		{
			if (s.getName().equalsIgnoreCase(name))
			{
				return s;
			}
		}
		return null;
	}

	private static BufferedImage createIcon()
	{
		BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(new Color(0x9aa0a6));
		g.fill(new RoundRectangle2D.Float(2, 1, 12, 14, 10, 8));
		g.setColor(new Color(0x6c7176));
		g.fillRect(8, 2, 6, 12);
		g.setColor(new Color(0x15130f));
		g.setStroke(new BasicStroke(1.6f));
		g.drawLine(3, 7, 7, 7);
		g.drawLine(9, 7, 13, 7);
		g.setColor(new Color(0xc9ced2));
		g.drawLine(8, 2, 8, 14);
		g.dispose();
		return img;
	}
}
