package com.farvalho.partyhud;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Inject;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.HeadIcon;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.party.PartyMember;
import net.runelite.client.party.PartyService;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.util.ImageUtil;

class PartyHudOverlay extends Overlay
{
	private static final int PADDING = 3;
	private static final int NAME_HEIGHT = 18;
	private static final int BAR_HEIGHT = 14;
	private static final int FRAME_GAP = 4;
	private static final int FRAME_HEIGHT = NAME_HEIGHT + 3 * BAR_HEIGHT + 2 * PADDING;
	private static final int COMPACT_HEIGHT = NAME_HEIGHT + 2 * PADDING;
	private static final float FADED_ALPHA = 0.4f;

	private static final Color BACKGROUND = new Color(20, 20, 20, 170);
	private static final Color BAR_BACKGROUND = new Color(0, 0, 0, 150);
	private static final Color HITPOINTS = new Color(40, 140, 50);
	private static final Color HITPOINTS_LOW = new Color(180, 150, 20);
	private static final Color HITPOINTS_CRITICAL = new Color(170, 35, 30);
	private static final Color PRAYER = new Color(35, 65, 160);
	private static final Color SPECIAL = new Color(40, 120, 170);

	private final Client client;
	private final PartyService partyService;
	private final PartyHudConfig config;

	private final SpriteManager spriteManager;
	private final Map<Integer, BufferedImage> headIcons = new HashMap<>();

	/** Each member's world by member id, filled in by the plugin */
	@Getter
	private final Map<Long, Integer> worlds = new ConcurrentHashMap<>();

	@Inject
	private PartyHudOverlay(Client client, PartyService partyService, PartyHudConfig config, SpriteManager spriteManager)
	{
		this.spriteManager = spriteManager;
		this.client = client;
		this.partyService = partyService;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!partyService.isInParty())
		{
			return null;
		}

		graphics.setFont(FontManager.getRunescapeSmallFont());

		final int width = config.frameWidth();
		final boolean compact = config.compactMode();
		final int height = compact ? COMPACT_HEIGHT : FRAME_HEIGHT;
		final int columns = Math.max(1, config.columns());
		final PartyMember local = partyService.getLocalMember();
		int count = 0;

		for (PartyMember member : partyService.getMembers())
		{
			if (!member.isLoggedIn() || (member == local && !config.showSelf()))
			{
				continue;
			}

			// Fill each row left to right before starting the next
			final Graphics2D frame = (Graphics2D) graphics.create();
			frame.translate(count % columns * (width + FRAME_GAP), count / columns * (height + FRAME_GAP));
			if (member != local && config.fadeDistant() && isAway(member))
			{
				frame.setComposite(AlphaComposite.SrcOver.derive(FADED_ALPHA));
			}

			if (compact)
			{
				renderCompactFrame(frame, member, member == local, width);
			}
			else
			{
				renderFrame(frame, member, member == local, width);
			}
			frame.dispose();
			count++;
		}

		if (count == 0)
		{
			return null;
		}

		final int usedColumns = Math.min(columns, count);
		final int rows = (count + columns - 1) / columns;
		return new Dimension(usedColumns * (width + FRAME_GAP) - FRAME_GAP, rows * (height + FRAME_GAP) - FRAME_GAP);
	}

	private boolean isAway(PartyMember member)
	{
		// Unknown for members without this plugin, leaving only the distance check
		final Integer world = worlds.get(member.getMemberId());
		if (world != null && world != client.getWorld())
		{
			return true;
		}

		final Player player = client.getLocalPlayer();
		// distanceTo is huge for another floor, so that fades too
		return player != null && member.getCoord() != null
			&& player.getWorldLocation().distanceTo(member.getCoord()) > config.fadeDistance();
	}

	private static String name(PartyMember member, boolean isSelf)
	{
		return isSelf ? member.getDisplayName() + " (me)" : member.getDisplayName();
	}

	private void renderCompactFrame(Graphics2D graphics, PartyMember member, boolean isSelf, int width)
	{
		graphics.setColor(BACKGROUND);
		graphics.fillRect(0, 0, width, COMPACT_HEIGHT);

		final int current = member.getStatBoost(Skill.HITPOINTS);
		final int max = member.getStatBase(Skill.HITPOINTS);
		final int barWidth = width - 2 * PADDING;
		graphics.setColor(BAR_BACKGROUND);
		graphics.fillRect(PADDING, PADDING, barWidth, NAME_HEIGHT);
		graphics.setColor(hitpointsColor(current, max));
		graphics.fillRect(PADDING, PADDING, filledWidth(barWidth, current, max), NAME_HEIGHT);

		final String name = name(member, isSelf);
		drawText(graphics, name, (width - graphics.getFontMetrics().stringWidth(name)) / 2, PADDING, NAME_HEIGHT);
		renderProtectionPrayer(graphics, member, PADDING, width);
	}

	private void renderFrame(Graphics2D graphics, PartyMember member, boolean isSelf, int width)
	{
		graphics.setColor(BACKGROUND);
		graphics.fillRect(0, 0, width, FRAME_HEIGHT);
		drawText(graphics, name(member, isSelf), PADDING, PADDING, NAME_HEIGHT);
		renderProtectionPrayer(graphics, member, PADDING, width);

		int barY = PADDING + NAME_HEIGHT;
		final Color hitpoints = hitpointsColor(member.getStatBoost(Skill.HITPOINTS), member.getStatBase(Skill.HITPOINTS));
		renderStat(graphics, member, Skill.HITPOINTS, hitpoints, barY, width);
		barY += BAR_HEIGHT;
		renderStat(graphics, member, Skill.PRAYER, PRAYER, barY, width);
		barY += BAR_HEIGHT;
		renderBar(graphics, member.getSpecEnergy(), 100, member.getSpecEnergy() + "%", SPECIAL, barY, width);
	}

	private void renderProtectionPrayer(Graphics2D graphics, PartyMember member, int y, int width)
	{
		final int frame = protectionHeadIcon(member);
		final BufferedImage icon = frame < 0 ? null : headIcon(frame);
		if (icon == null)
		{
			return;
		}

		graphics.drawImage(icon, width - PADDING - icon.getWidth(), y + (NAME_HEIGHT - icon.getHeight()) / 2, null);
	}

	/**
	 * The overhead icons are bolder than the prayer tab ones and stay readable when small.
	 */
	private BufferedImage headIcon(int frame)
	{
		BufferedImage icon = headIcons.get(frame);
		if (icon == null)
		{
			final BufferedImage sprite = spriteManager.getSprite(SpriteID.HEADICONS_PRAYER, frame);
			if (sprite == null)
			{
				return null;
			}

			icon = fit(trim(sprite), NAME_HEIGHT);
			headIcons.put(frame, icon);
		}
		return icon;
	}

	/** Cuts off the transparent border, so the whole space goes to the picture */
	private static BufferedImage trim(BufferedImage image)
	{
		int left = image.getWidth();
		int top = image.getHeight();
		int right = -1;
		int bottom = -1;
		for (int x = 0; x < image.getWidth(); x++)
		{
			for (int y = 0; y < image.getHeight(); y++)
			{
				if (image.getRGB(x, y) >>> 24 != 0)
				{
					left = Math.min(left, x);
					top = Math.min(top, y);
					right = Math.max(right, x);
					bottom = Math.max(bottom, y);
				}
			}
		}
		return right < 0 ? image : image.getSubimage(left, top, right - left + 1, bottom - top + 1);
	}

	/** Smoothly shrinks an image to fit a square. Smaller ones are left alone to stay sharp. */
	private static BufferedImage fit(BufferedImage image, int size)
	{
		final int longest = Math.max(image.getWidth(), image.getHeight());
		return longest <= size ? image : ImageUtil.resizeImage(image, size, size, true);
	}

	private static int protectionHeadIcon(PartyMember member)
	{
		if (member.getPrayers() == null)
		{
			return -1;
		}
		if (member.getPrayers().contains(Prayer.PROTECT_FROM_MELEE))
		{
			return HeadIcon.MELEE.ordinal();
		}
		if (member.getPrayers().contains(Prayer.PROTECT_FROM_MISSILES))
		{
			return HeadIcon.RANGED.ordinal();
		}
		return member.getPrayers().contains(Prayer.PROTECT_FROM_MAGIC) ? HeadIcon.MAGIC.ordinal() : -1;
	}

	private static Color hitpointsColor(int current, int max)
	{
		// Yellow from 40% down, red from 10% down
		if (current * 10 <= max)
		{
			return HITPOINTS_CRITICAL;
		}
		return current * 5 <= max * 2 ? HITPOINTS_LOW : HITPOINTS;
	}

	private void renderStat(Graphics2D graphics, PartyMember member, Skill skill, Color color, int y, int width)
	{
		final int current = member.getStatBoost(skill);
		final int max = member.getStatBase(skill);
		renderBar(graphics, current, max, current + " / " + max, color, y, width);
	}

	private void renderBar(Graphics2D graphics, int value, int max, String label, Color color, int y, int width)
	{
		final int barWidth = width - 2 * PADDING;
		final int filled = filledWidth(barWidth, value, max);

		graphics.setColor(BAR_BACKGROUND);
		graphics.fillRect(PADDING, y, barWidth, BAR_HEIGHT - 1);
		graphics.setColor(color);
		graphics.fillRect(PADDING, y, filled, BAR_HEIGHT - 1);

		final FontMetrics metrics = graphics.getFontMetrics();
		drawText(graphics, label, (width - metrics.stringWidth(label)) / 2, y, BAR_HEIGHT - 1);
	}

	private static int filledWidth(int barWidth, int value, int max)
	{
		// Boosted values can exceed the maximum, so clamp the fill
		return max <= 0 ? 0 : Math.min(barWidth, Math.max(0, barWidth * value / max));
	}

	private void drawText(Graphics2D graphics, String text, int x, int y, int height)
	{
		// Centre on the drawn height of a digit: the font's reported ascent leaves text stuck to the top
		final Rectangle2D digit = graphics.getFont()
			.createGlyphVector(graphics.getFontRenderContext(), "0")
			.getVisualBounds();
		final int baseline = y + (int) Math.round((height - digit.getHeight()) / 2 - digit.getY());
		graphics.setColor(Color.BLACK);
		graphics.drawString(text, x + 1, baseline + 1);
		graphics.setColor(Color.WHITE);
		graphics.drawString(text, x, baseline);
	}
}
