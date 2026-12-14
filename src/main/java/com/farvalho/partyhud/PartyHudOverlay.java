package com.farvalho.partyhud;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import javax.inject.Inject;
import net.runelite.api.Skill;
import net.runelite.client.party.PartyMember;
import net.runelite.client.party.PartyService;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;

class PartyHudOverlay extends Overlay
{
	private static final int PADDING = 3;
	private static final int NAME_HEIGHT = 14;
	private static final int BAR_HEIGHT = 14;
	private static final int FRAME_GAP = 4;
	private static final int FRAME_HEIGHT = NAME_HEIGHT + 3 * BAR_HEIGHT + 2 * PADDING;

	private static final Color BACKGROUND = new Color(20, 20, 20, 170);
	private static final Color BAR_BACKGROUND = new Color(0, 0, 0, 150);
	private static final Color HITPOINTS = new Color(40, 140, 50);
	private static final Color HITPOINTS_LOW = new Color(180, 150, 20);
	private static final Color HITPOINTS_CRITICAL = new Color(170, 35, 30);
	private static final Color PRAYER = new Color(35, 65, 160);
	private static final Color SPECIAL = new Color(40, 120, 170);

	private final PartyService partyService;
	private final PartyHudConfig config;

	@Inject
	private PartyHudOverlay(PartyService partyService, PartyHudConfig config)
	{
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
		final PartyMember local = partyService.getLocalMember();
		int y = 0;

		for (PartyMember member : partyService.getMembers())
		{
			if (!member.isLoggedIn() || (member == local && !config.showSelf()))
			{
				continue;
			}

			renderFrame(graphics, member, member == local, y, width);
			y += FRAME_HEIGHT + FRAME_GAP;
		}

		return y == 0 ? null : new Dimension(width, y - FRAME_GAP);
	}

	private void renderFrame(Graphics2D graphics, PartyMember member, boolean isSelf, int y, int width)
	{
		graphics.setColor(BACKGROUND);
		graphics.fillRect(0, y, width, FRAME_HEIGHT);
		drawText(graphics, isSelf ? member.getDisplayName() + " (me)" : member.getDisplayName(), PADDING, y + PADDING, NAME_HEIGHT);

		int barY = y + PADDING + NAME_HEIGHT;
		final Color hitpoints = hitpointsColor(member.getStatBoost(Skill.HITPOINTS), member.getStatBase(Skill.HITPOINTS));
		renderStat(graphics, member, Skill.HITPOINTS, hitpoints, barY, width);
		barY += BAR_HEIGHT;
		renderStat(graphics, member, Skill.PRAYER, PRAYER, barY, width);
		barY += BAR_HEIGHT;
		renderBar(graphics, member.getSpecEnergy(), 100, member.getSpecEnergy() + "%", SPECIAL, barY, width);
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
		// Boosted values can exceed the maximum, so clamp the fill
		final int filled = max <= 0 ? 0 : Math.min(barWidth, Math.max(0, barWidth * value / max));

		graphics.setColor(BAR_BACKGROUND);
		graphics.fillRect(PADDING, y, barWidth, BAR_HEIGHT - 1);
		graphics.setColor(color);
		graphics.fillRect(PADDING, y, filled, BAR_HEIGHT - 1);

		final FontMetrics metrics = graphics.getFontMetrics();
		drawText(graphics, label, (width - metrics.stringWidth(label)) / 2, y, BAR_HEIGHT - 1);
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
