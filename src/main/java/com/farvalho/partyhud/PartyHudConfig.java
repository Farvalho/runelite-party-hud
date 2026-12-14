package com.farvalho.partyhud;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;

@ConfigGroup("party-hud")
public interface PartyHudConfig extends Config
{
	@ConfigItem(
		keyName = "showSelf",
		name = "Show yourself",
		description = "Include your own frame in the HUD",
		position = 1
	)
	default boolean showSelf()
	{
		return false;
	}

	@Range(min = 80, max = 300)
	@ConfigItem(
		keyName = "frameWidth",
		name = "Frame width",
		description = "Width of each party frame in pixels",
		position = 2
	)
	default int frameWidth()
	{
		return 130;
	}
}
