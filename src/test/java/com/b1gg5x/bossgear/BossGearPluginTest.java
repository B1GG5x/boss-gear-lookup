package com.b1gg5x.bossgear;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class BossGearPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(BossGearPlugin.class);
		RuneLite.main(args);
	}
}