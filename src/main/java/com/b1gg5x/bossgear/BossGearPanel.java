package com.b1gg5x.bossgear;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import lombok.Getter;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.IconTextField;
import net.runelite.client.util.LinkBrowser;

class BossGearPanel extends PluginPanel
{
	private static final int TEXT_WIDTH = 175;
	private static final Color GOLD = new Color(0xff981f);
	private static final Color MET = new Color(0x3fdc3f);
	private static final Color UNMET = new Color(0xff6b5b);
	private static final Color DIM = new Color(0xa8a8a8);

	private final BossGearPlugin plugin;
	private final BossGearConfig config;
	private final List<BossData.Boss> bosses;
	private final IconTextField search = new IconTextField();
	private final JPanel content = new JPanel();

	@Getter
	private BossData.Boss currentBoss;
	private int setupIndex;
	private boolean loggedIn;
	private Map<String, Integer> levels = Collections.emptyMap();
	private Map<Quest, QuestState> quests = Collections.emptyMap();

	BossGearPanel(BossGearPlugin plugin, BossGearConfig config, List<BossData.Boss> bosses)
	{
		this.plugin = plugin;
		this.config = config;
		this.bosses = bosses;

		setLayout(new BorderLayout(0, 8));
		setBorder(new EmptyBorder(10, 10, 10, 10));
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		search.setIcon(IconTextField.Icon.SEARCH);
		search.setPreferredSize(new Dimension(PANEL_WIDTH - 20, 30));
		search.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		search.setHoverBackgroundColor(ColorScheme.DARK_GRAY_HOVER_COLOR);
		search.setToolTipText("Search bosses");
		search.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e)
			{
				showList();
			}

			@Override
			public void removeUpdate(DocumentEvent e)
			{
				showList();
			}

			@Override
			public void changedUpdate(DocumentEvent e)
			{
				showList();
			}
		});
		add(search, BorderLayout.NORTH);

		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
		content.setBackground(ColorScheme.DARK_GRAY_COLOR);
		add(content, BorderLayout.CENTER);
		showList();
	}

	int getShownLevel(String skill)
	{
		return levels.getOrDefault(skill, -1);
	}

	void rerender()
	{
		if (currentBoss != null)
		{
			renderBoss();
		}
		else
		{
			showList();
		}
	}

	private void showList()
	{
		currentBoss = null;
		content.removeAll();
		String q = search.getText().trim().toLowerCase();
		int shown = 0;
		for (BossData.Boss b : bosses)
		{
			if (!q.isEmpty() && !b.getName().toLowerCase().contains(q))
			{
				continue;
			}
			long gear = b.getSetups().stream().filter(BossData.Setup::isEquipment).count();
			long inv = b.getSetups().size() - gear;
			put(row(b.getName(), gear + " gear tables, " + inv + " inventories", () -> showBoss(b)));
			shown++;
		}
		if (shown == 0)
		{
			put(text("No boss matches that search.", DIM));
		}
		put(Box.createVerticalStrut(8));
		put(text("Gear, inventories and requirements from the OSRS Wiki (CC BY-NC-SA 3.0).", DIM));
		refresh();
	}

	void showBoss(BossData.Boss boss)
	{
		currentBoss = boss;
		setupIndex = 0;
		levels = Collections.emptyMap();
		quests = Collections.emptyMap();
		loggedIn = false;
		renderBoss();
		plugin.refreshStatus();
	}

	void applyStatus(BossData.Boss boss, boolean loggedIn, Map<String, Integer> levels, Map<Quest, QuestState> quests)
	{
		if (boss != currentBoss)
		{
			return;
		}
		this.loggedIn = loggedIn;
		this.levels = new HashMap<>(levels);
		this.quests = new HashMap<>(quests);
		renderBoss();
	}

	private void renderBoss()
	{
		BossData.Boss boss = currentBoss;
		content.removeAll();

		put(link("< All bosses", this::showList));
		JLabel title = new JLabel(boss.getName());
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		title.setBorder(new EmptyBorder(6, 0, 2, 0));
		put(title);
		put(link("Open strategy page on the wiki", () -> LinkBrowser.browse(boss.wikiUrl())));

		// Minimum requirements
		header("Requirements");
		if (boss.getRequirements().isEmpty())
		{
			put(text("None listed on the wiki.", DIM));
		}
		for (String line : boss.getRequirements())
		{
			List<Quest> qs = plugin.questsIn(line);
			Color c = Color.WHITE;
			String mark = "";
			if (loggedIn && !qs.isEmpty())
			{
				boolean all = qs.stream().allMatch(q -> quests.get(q) == QuestState.FINISHED);
				c = all ? MET : UNMET;
				mark = all ? "[done] " : "[not done] ";
			}
			put(text(mark + line, c));
		}

		// Skill levels
		if (!boss.getSkills().isEmpty())
		{
			header("Skill levels");
			if (!loggedIn)
			{
				put(text("Log in to compare with your levels.", DIM));
			}
			for (BossData.SkillLevel s : boss.getSkills())
			{
				Integer mine = levels.get(s.getSkill());
				String kind = s.isRequired() ? "Required" : "Suggested";
				String line = s.getSkill() + " " + s.getLevel() + " (" + kind + ")";
				Color c = Color.WHITE;
				if (loggedIn && mine != null)
				{
					line += " - you: " + mine;
					c = mine >= s.getLevel() ? MET : UNMET;
				}
				put(text(line, c));
				if (!s.getNote().isEmpty())
				{
					JLabel note = text(s.getNote(), DIM);
					note.setBorder(new EmptyBorder(0, 10, 4, 0));
					put(note);
				}
			}
		}

		// Setups
		List<BossData.Setup> setups = boss.getSetups();
		if (!setups.isEmpty())
		{
			header("Setups");
			String[] labels = new String[setups.size()];
			for (int i = 0; i < labels.length; i++)
			{
				BossData.Setup s = setups.get(i);
				labels[i] = (s.isEquipment() ? "Gear: " : "Inventory: ") + s.getLabel();
			}
			JComboBox<String> box = new JComboBox<>(labels);
			box.setSelectedIndex(Math.min(setupIndex, labels.length - 1));
			box.setMaximumSize(new Dimension(PANEL_WIDTH - 20, 28));
			box.setPreferredSize(new Dimension(PANEL_WIDTH - 20, 28));
			box.setFocusable(false);
			box.addActionListener(e ->
			{
				setupIndex = box.getSelectedIndex();
				renderBoss();
			});
			put(box);
			put(Box.createVerticalStrut(6));
			renderSetup(setups.get(Math.min(setupIndex, setups.size() - 1)));
		}

		put(Box.createVerticalStrut(10));
		put(text("From the OSRS Wiki (CC BY-NC-SA 3.0). Check the wiki for the latest version.", DIM));
		refresh();
	}

	private void renderSetup(BossData.Setup setup)
	{
		if (setup.isEquipment())
		{
			boolean budget = config.budgetFirst();
			put(text(budget ? "Each slot lists the most accessible option first, best in slot last."
				: "Each slot lists best in slot first.", DIM));
			for (BossData.Slot slot : setup.getSlots())
			{
				put(slotHeader(slot.getSlot()));
				List<String> opts = new ArrayList<>(slot.getOptions());
				int n = opts.size();
				if (budget)
				{
					Collections.reverse(opts);
				}
				for (int i = 0; i < n; i++)
				{
					int tier = budget ? n - i : i + 1;
					put(text(tier + ". " + opts.get(i), tier == 1 ? MET : Color.WHITE));
				}
			}
			return;
		}

		if (!setup.getSlots().isEmpty())
		{
			put(slotHeader("Worn"));
			for (BossData.Slot slot : setup.getSlots())
			{
				put(text(capitalise(slot.getSlot()) + ": " + slot.getOptions().get(0), Color.WHITE));
			}
		}
		put(slotHeader("Inventory"));
		for (String item : setup.getInventory())
		{
			put(text(item, Color.WHITE));
		}
		if (!setup.getRunes().isEmpty())
		{
			put(slotHeader("Rune pouch"));
			put(text(String.join(", ", setup.getRunes()), Color.WHITE));
		}
		if (config.showNotes() && !setup.getNotes().isEmpty())
		{
			put(slotHeader("Notes"));
			for (String note : setup.getNotes())
			{
				put(text("- " + note, DIM));
			}
		}
	}

	private void refresh()
	{
		content.revalidate();
		content.repaint();
	}

	private void put(Component c)
	{
		if (c instanceof JComponent)
		{
			((JComponent) c).setAlignmentX(LEFT_ALIGNMENT);
		}
		content.add(c);
	}

	private void header(String s)
	{
		JLabel l = new JLabel(s);
		l.setFont(FontManager.getRunescapeBoldFont());
		l.setForeground(GOLD);
		l.setBorder(BorderFactory.createCompoundBorder(
			new EmptyBorder(12, 0, 4, 0),
			BorderFactory.createMatteBorder(0, 0, 1, 0, ColorScheme.MEDIUM_GRAY_COLOR)));
		put(l);
	}

	private JLabel slotHeader(String s)
	{
		JLabel l = new JLabel(capitalise(s));
		l.setFont(FontManager.getRunescapeSmallFont());
		l.setForeground(GOLD);
		l.setBorder(new EmptyBorder(6, 0, 1, 0));
		return l;
	}

	private static JLabel text(String s, Color color)
	{
		JLabel l = new JLabel("<html><body style='width:" + TEXT_WIDTH + "px'>" + esc(s) + "</body></html>");
		l.setForeground(color);
		l.setFont(FontManager.getRunescapeSmallFont());
		l.setBorder(new EmptyBorder(1, 0, 1, 0));
		return l;
	}

	private JLabel link(String s, Runnable action)
	{
		JLabel l = text(s, GOLD);
		l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		l.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				action.run();
			}
		});
		return l;
	}

	private JPanel row(String name, String sub, Runnable action)
	{
		JPanel p = new JPanel(new BorderLayout());
		p.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		p.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 0, 2, 0, ColorScheme.DARK_GRAY_COLOR),
			new EmptyBorder(6, 8, 6, 8)));
		p.setMaximumSize(new Dimension(PANEL_WIDTH, 60));
		JLabel n = new JLabel(name);
		n.setForeground(Color.WHITE);
		n.setFont(FontManager.getRunescapeFont());
		JLabel s = new JLabel(sub);
		s.setForeground(DIM);
		s.setFont(FontManager.getRunescapeSmallFont());
		p.add(n, BorderLayout.NORTH);
		p.add(s, BorderLayout.SOUTH);
		p.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		p.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				action.run();
			}

			@Override
			public void mouseEntered(MouseEvent e)
			{
				p.setBackground(ColorScheme.DARK_GRAY_HOVER_COLOR);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				p.setBackground(ColorScheme.DARKER_GRAY_COLOR);
			}
		});
		return p;
	}

	private static String capitalise(String s)
	{
		return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	private static String esc(String s)
	{
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
