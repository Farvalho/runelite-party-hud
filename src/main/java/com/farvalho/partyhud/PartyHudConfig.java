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

	@ConfigItem(
		keyName = "fadeDistant",
		name = "Fade distant members",
		description = "Fade frames of members who are far away, on another floor or on another world",
		position = 6
	)
	default boolean fadeDistant()
	{
		return true;
	}

	@Range(min = 5, max = 200)
	@ConfigItem(
		keyName = "fadeDistance",
		name = "Fade distance",
		description = "How many tiles away a member is before their frame fades",
		position = 7
	)
	default int fadeDistance()
	{
		return 30;
	}

	@ConfigItem(
		keyName = "shareWorld",
		name = "Share my world",
		description = "Tell party members which world you're on, so your frame fades for those elsewhere",
		position = 8
	)
	default boolean shareWorld()
	{
		return false;
	}
}
