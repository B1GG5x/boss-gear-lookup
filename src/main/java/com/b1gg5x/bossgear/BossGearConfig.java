package com.b1gg5x.bossgear;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(BossGearConfig.GROUP)
public interface BossGearConfig extends Config
{
	String GROUP = "bossgearlookup";

	@ConfigItem(
		keyName = "budgetFirst",
		name = "Most accessible gear first",
		description = "List each slot's gear from the most accessible option up to best in slot. Handy for ironmen.",
		position = 1
	)
	default boolean budgetFirst()
	{
		return true;
	}

	@ConfigItem(
		keyName = "npcMenuEntry",
		name = "Right-click gear lookup",
		description = "Add a 'Gear lookup' option when right-clicking a boss, which opens its setup in the side panel.",
		position = 2
	)
	default boolean npcMenuEntry()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showNotes",
		name = "Show inventory notes",
		description = "Show the wiki's notes under each inventory setup.",
		position = 3
	)
	default boolean showNotes()
	{
		return true;
	}
}
