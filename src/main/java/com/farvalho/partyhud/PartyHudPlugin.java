package com.farvalho.partyhud;

import com.google.inject.Provides;
import javax.inject.Inject;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDependency;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.party.PartyPlugin;
import net.runelite.client.ui.overlay.OverlayManager;

@PluginDescriptor(
	name = "Party HUD",
	description = "On-screen party frames showing each member's hitpoints, prayer and special attack",
	tags = {"party", "hud", "frames", "raid"}
)
@PluginDependency(PartyPlugin.class)
public class PartyHudPlugin extends Plugin
{
	@Inject
	private OverlayManager overlayManager;

	@Inject
	private PartyHudOverlay overlay;

	@Override
	protected void startUp()
	{
		overlayManager.add(overlay);
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(overlay);
	}

	@Provides
	PartyHudConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(PartyHudConfig.class);
	}
}
