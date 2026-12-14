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

	@ConfigItem(
		keyName = "shareItems",
		name = "Share my items",
		description = "Let party members running Party HUD see your equipment and inventory",
		position = 3
	)
	default boolean shareItems()
	{
		return false;
	}

	@ConfigItem(
		keyName = "compactMode",
		name = "Compact mode",
		description = "Show each member as a single hitpoints bar with their name",
		position = 4
	)
	default boolean compactMode()
	{
		return false;
	}

	@Range(min = 1, max = 8)
	@ConfigItem(
		keyName = "columns",
		name = "Number of columns",
		description = "How many frames to place side by side",
		position = 5
	)
	default int columns()
	{
		return 1;
	}
}
