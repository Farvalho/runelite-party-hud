package com.farvalho.partyhud;

import com.google.inject.Provides;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.events.GameTick;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PartyChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.party.PartyDataService;
import net.runelite.client.party.PartyDataType;
import net.runelite.client.party.PartyMember;
import net.runelite.client.party.PartyService;
import net.runelite.client.party.WSClient;
import net.runelite.client.party.events.UserJoin;
import net.runelite.client.party.events.UserPart;
import net.runelite.client.party.messages.PartyData;
import net.runelite.client.party.messages.UserSync;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDependency;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.party.PartyPlugin;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;

@PluginDescriptor(
	name = "Party HUD",
	description = "Party frames with HP, prayer, spec and protection prayer, plus a sidebar for shared gear and inventory",
	tags = {"party", "hud", "frames", "raid", "prayer", "gear", "equipment", "inventory"}
)
@PluginDependency(PartyPlugin.class)
public class PartyHudPlugin extends Plugin
{
	@Inject
	private OverlayManager overlayManager;

	@Inject
	private PartyHudOverlay overlay;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ItemManager itemManager;

	@Inject
	private PartyService partyService;

	@Inject
	private PartyDataService partyDataService;

	@Inject
	private PartyHudConfig config;

	@Inject
	private Client client;

	@Inject
	private WSClient wsClient;

	/** The world last sent to the party, or 0 to send it again */
	private volatile int sentWorld;

	private PartyHudPanel panel;
	private NavigationButton navButton;

	@Override
	protected void startUp()
	{
		overlayManager.add(overlay);
		wsClient.registerMessage(PartyHudWorld.class);
		sentWorld = 0;

		panel = injector.getInstance(PartyHudPanel.class);
		navButton = NavigationButton.builder()
			.tooltip("Party HUD")
			.icon(createIcon())
			.priority(9)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);

		partyDataService.subscribe(this, PartyDataType.ACTIVE_PRAYERS);
		if (config.shareItems())
		{
			startSharing();
		}
		else
		{
			requestSync();
		}
		refreshPanel();
	}

	@Override
	protected void shutDown()
	{
		stopSharing();
		if (config.shareWorld())
		{
			clearWorld();
		}
		partyDataService.unsubscribe(this, PartyDataType.ACTIVE_PRAYERS);
		clientToolbar.removeNavigation(navButton);
		overlayManager.remove(overlay);
		wsClient.unregisterMessage(PartyHudWorld.class);
		overlay.getWorlds().clear();
		panel = null;
		navButton = null;
	}

	@Provides
	PartyHudConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(PartyHudConfig.class);
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!event.getGroup().equals("party-hud"))
		{
			return;
		}

		if (event.getKey().equals("shareWorld"))
		{
			if (config.shareWorld())
			{
				sentWorld = 0;
			}
			else
			{
				clearWorld();
			}
			return;
		}

		if (!event.getKey().equals("shareItems"))
		{
			return;
		}

		if (config.shareItems())
		{
			startSharing();
		}
		else
		{
			stopSharing();
		}
	}

	@Subscribe
	public void onPartyChanged(PartyChanged event)
	{
		overlay.getWorlds().clear();
		sentWorld = 0;
		refreshPanel();
	}

	@Subscribe
	public void onUserJoin(UserJoin event)
	{
		// The newcomer doesn't know our world yet
		sentWorld = 0;
		refreshPanel();
	}

	@Subscribe
	public void onUserPart(UserPart event)
	{
		overlay.getWorlds().remove(event.getMemberId());
		refreshPanel();
	}

	@Subscribe
	public void onPartyData(PartyData event)
	{
		refreshPanel();
	}

	@Subscribe
	public void onUserSync(UserSync event)
	{
		sentWorld = 0;
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		final int world = client.getWorld();
		if (config.shareWorld() && world != sentWorld && partyService.isInParty())
		{
			sentWorld = world;
			partyService.send(new PartyHudWorld(world));
		}
	}

	@Subscribe
	public void onPartyHudWorld(PartyHudWorld event)
	{
		// 0 means they've stopped sharing it
		if (event.getWorld() == 0)
		{
			overlay.getWorlds().remove(event.getMemberId());
		}
		else
		{
			overlay.getWorlds().put(event.getMemberId(), event.getWorld());
		}
	}

	private void clearWorld()
	{
		if (partyService.isInParty())
		{
			partyService.send(new PartyHudWorld(0));
		}
	}

	private void startSharing()
	{
		partyDataService.subscribe(this, PartyDataType.INV, PartyDataType.WORN,
			PartyDataType.RUNE_POUCH, PartyDataType.QUIVER);

		requestSync();
	}

	private void requestSync()
	{
		// Data is otherwise only sent when it next changes, so ask for a resync
		if (partyService.isInParty())
		{
			partyService.send(new UserSync());
		}
	}

	private void stopSharing()
	{
		partyDataService.unsubscribe(this, PartyDataType.INV, PartyDataType.WORN,
			PartyDataType.RUNE_POUCH, PartyDataType.QUIVER);

		// Clear what the others are still showing for us
		if (partyService.isInParty())
		{
			final PartyData empty = new PartyData();
			empty.setInv(new int[0]);
			empty.setWorn(new int[0]);
			empty.setRunePouch(new int[0]);
			empty.setQuiver(new int[0]);
			partyService.send(empty);
		}
	}

	private void refreshPanel()
	{
		// Run later on the client thread: the party services must apply the event first,
		// and item names can only be read there
		clientThread.invokeLater(() ->
		{
			final List<PartyHudPanel.Member> members = snapshotMembers();
			SwingUtilities.invokeLater(() ->
			{
				if (panel != null)
				{
					panel.update(members);
				}
			});
		});
	}

	private List<PartyHudPanel.Member> snapshotMembers()
	{
		if (!partyService.isInParty())
		{
			return null;
		}

		final PartyMember local = partyService.getLocalMember();
		final List<PartyHudPanel.Member> members = new ArrayList<>();
		for (PartyMember member : partyService.getMembers())
		{
			if (member.isLoggedIn())
			{
				final String name = member.getDisplayName() + (member == local ? " (me)" : "");
				members.add(new PartyHudPanel.Member(member.getMemberId(), name,
					snapshotItems(member.getWorn()), snapshotItems(member.getInv()),
					snapshotItems(member.getRunepouch()), snapshotItem(member.getQuiver())));
			}
		}
		return members;
	}

	private List<PartyHudPanel.Slot> snapshotItems(Item[] items)
	{
		// An empty array means they stopped sharing
		if (items == null || items.length == 0)
		{
			return null;
		}

		final List<PartyHudPanel.Slot> slots = new ArrayList<>(items.length);
		for (Item item : items)
		{
			slots.add(snapshotItem(item));
		}
		return slots;
	}

	private PartyHudPanel.Slot snapshotItem(Item item)
	{
		return item == null ? null : new PartyHudPanel.Slot(item.getId(), item.getQuantity(),
			itemManager.getItemComposition(item.getId()).getMembersName());
	}

	private static BufferedImage createIcon()
	{
		// Three stacked party frames
		final BufferedImage icon = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = icon.createGraphics();
		final Color[] colors = {new Color(40, 140, 50), new Color(35, 65, 160), new Color(40, 120, 170)};
		for (int i = 0; i < colors.length; i++)
		{
			graphics.setColor(colors[i]);
			graphics.fillRect(1, 1 + i * 5, 14, 4);
		}
		graphics.dispose();
		return icon;
	}
}
