package com.farvalho.partyhud;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import javax.inject.Inject;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import lombok.Value;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.PluginErrorPanel;

/**
 * Sidebar listing each party member's equipment and inventory.
 * Everything here runs on the Swing thread, working from snapshots taken on the client thread.
 */
class PartyHudPanel extends PluginPanel
{
	private static final int INVENTORY_SIZE = 28;
	private static final int INVENTORY_COLUMNS = 4;
	private static final int EQUIPMENT_COLUMNS = 3;
	private static final Dimension SLOT_SIZE = new Dimension(40, 36);

	/** Equipment slot indices laid out as in the game's equipment tab, -1 being a gap */
	private static final int[] EQUIPMENT_LAYOUT = {
		-1, 0, -1,
		1, 2, 13,
		3, 4, 5,
		-1, 7, -1,
		9, 10, 12,
	};

	@Value
	static class Slot
	{
		int id;
		int quantity;
		String name;
	}

	@Value
	static class Member
	{
		long id;
		String name;
		/** Indexed by slot, with nulls for empty slots. The list itself is null if never shared. */
		List<Slot> equipment;
		List<Slot> inventory;
		List<Slot> runePouch;
		/** Ammunition stored in the quiver */
		Slot quiver;
	}

	private final ItemManager itemManager;
	private final Set<Long> collapsed = new HashSet<>();
	private List<Member> members;
	private boolean built;

	@Inject
	private PartyHudPanel(ItemManager itemManager)
	{
		this.itemManager = itemManager;
		setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
	}

	/**
	 * @param newMembers the members to show, or null when not in a party
	 */
	void update(List<Member> newMembers)
	{
		// Party data arrives constantly, so only rebuild when something visible changed
		if (built && Objects.equals(members, newMembers))
		{
			return;
		}

		members = newMembers;
		built = true;
		rebuild();
	}

	private void rebuild()
	{
		removeAll();

		final boolean empty = members == null || members.isEmpty();

		if (empty)
		{
			final PluginErrorPanel message = new PluginErrorPanel();
			message.setContent("Party HUD", members == null
				? "Join a party from the Party sidebar to see your members' items."
				: "Waiting for party members to log in.");
			add(message);
		}
		else
		{
			for (Member member : members)
			{
				add(memberBox(member));
			}
		}

		revalidate();
		repaint();
	}

	private static boolean isRunePouch(Slot item)
	{
		return item.getName().toLowerCase().contains("rune pouch");
	}

	private static boolean isQuiver(Slot item)
	{
		final String name = item.getName().toLowerCase();
		return name.contains("quiver") || name.contains("dizana");
	}

	private static String tooltip(Member member, Slot item)
	{
		final List<Slot> contents = new ArrayList<>();
		if (isRunePouch(item) && member.getRunePouch() != null)
		{
			member.getRunePouch().stream().filter(Objects::nonNull).forEach(contents::add);
		}
		else if (isQuiver(item) && member.getQuiver() != null)
		{
			contents.add(member.getQuiver());
		}

		if (contents.isEmpty())
		{
			return item.getName();
		}

		final StringBuilder text = new StringBuilder("<html>").append(item.getName());
		for (Slot inside : contents)
		{
			text.append("<br>").append(inside.getName()).append(" x ").append(String.format("%,d", inside.getQuantity()));
		}
		return text.append("</html>").toString();
	}

	private static Border boxBorder()
	{
		return BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 0, 6, 0, ColorScheme.DARK_GRAY_COLOR),
			BorderFactory.createEmptyBorder(6, 6, 6, 6));
	}

	private static JLabel smallLabel(String text)
	{
		final JLabel label = new JLabel(text);
		label.setFont(FontManager.getRunescapeSmallFont());
		return label;
	}

	private JPanel memberBox(Member member)
	{
		final boolean open = !collapsed.contains(member.getId());

		final JPanel box = new JPanel(new BorderLayout(0, 6));
		box.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		box.setBorder(boxBorder());

		final JLabel header = new JLabel((open ? "- " : "+ ") + member.getName());
		header.setFont(FontManager.getRunescapeBoldFont());
		header.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		header.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (!collapsed.remove(member.getId()))
				{
					collapsed.add(member.getId());
				}
				rebuild();
			}
		});
		box.add(header, BorderLayout.NORTH);

		if (!open)
		{
			return box;
		}

		if (member.getEquipment() == null && member.getInventory() == null)
		{
			final JLabel none = smallLabel("<html>No items shared. They need Party HUD with sharing turned on.</html>");
			box.add(none, BorderLayout.CENTER);
			return box;
		}

		final JPanel equipment = new JPanel(new GridLayout(0, EQUIPMENT_COLUMNS, 1, 1));
		equipment.setOpaque(false);
		for (int index : EQUIPMENT_LAYOUT)
		{
			equipment.add(index < 0 ? gap() : slot(member, member.getEquipment(), index));
		}

		final JPanel inventory = new JPanel(new GridLayout(0, INVENTORY_COLUMNS, 1, 1));
		inventory.setOpaque(false);
		for (int index = 0; index < INVENTORY_SIZE; index++)
		{
			inventory.add(slot(member, member.getInventory(), index));
		}

		final JPanel items = new JPanel(new BorderLayout(0, 8));
		items.setOpaque(false);
		items.add(centred(equipment), BorderLayout.NORTH);
		items.add(centred(inventory), BorderLayout.CENTER);
		box.add(items, BorderLayout.CENTER);
		return box;
	}

	private static JPanel centred(JPanel grid)
	{
		final JPanel wrapper = new JPanel();
		wrapper.setOpaque(false);
		wrapper.add(grid);
		return wrapper;
	}

	private static JLabel gap()
	{
		final JLabel label = new JLabel();
		label.setPreferredSize(SLOT_SIZE);
		return label;
	}

	private JLabel slot(Member member, List<Slot> items, int index)
	{
		final JLabel label = gap();
		label.setOpaque(true);
		label.setBackground(ColorScheme.DARK_GRAY_COLOR);
		label.setHorizontalAlignment(SwingConstants.CENTER);

		final Slot item = items == null || index >= items.size() ? null : items.get(index);
		if (item != null)
		{
			label.setToolTipText(tooltip(member, item));
			itemManager.getImage(item.getId(), item.getQuantity(), item.getQuantity() > 1).addTo(label);
		}

		return label;
	}
}
