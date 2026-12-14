package com.farvalho.partyhud;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import javax.inject.Inject;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import lombok.Value;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.IconTextField;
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
	private final IconTextField search = new IconTextField();
	private final JPanel content = new JPanel();

	@Inject
	private PartyHudPanel(ItemManager itemManager)
	{
		this.itemManager = itemManager;
		setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
		setLayout(new BorderLayout(0, 8));

		search.setIcon(IconTextField.Icon.SEARCH);
		search.setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH - 16, 30));
		search.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		search.setHoverBackgroundColor(ColorScheme.DARK_GRAY_HOVER_COLOR);
		search.addClearListener(this::rebuild);
		search.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e)
			{
				rebuild();
			}

			@Override
			public void removeUpdate(DocumentEvent e)
			{
				rebuild();
			}

			@Override
			public void changedUpdate(DocumentEvent e)
			{
				rebuild();
			}
		});
		add(search, BorderLayout.NORTH);

		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
		add(content, BorderLayout.CENTER);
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
		content.removeAll();

		final boolean empty = members == null || members.isEmpty();
		search.setVisible(!empty);
		final String query = search.getText().trim().toLowerCase();

		if (empty)
		{
			final PluginErrorPanel message = new PluginErrorPanel();
			message.setContent("Party HUD", members == null
				? "Join a party from the Party sidebar to see your members' items."
				: "Waiting for party members to log in.");
			content.add(message);
		}
		else if (!query.isEmpty())
		{
			addSearchResults(query);
		}
		else
		{
			for (Member member : members)
			{
				content.add(memberBox(member));
			}
		}

		revalidate();
		repaint();
	}

	private void addSearchResults(String query)
	{
		// Item name, then how many each member has
		final Map<String, Map<String, Long>> results = new TreeMap<>();
		final List<String> notSharing = new ArrayList<>();

		for (Member member : members)
		{
			if (member.getEquipment() == null && member.getInventory() == null)
			{
				notSharing.add(member.getName());
				continue;
			}

			for (Slot item : carried(member))
			{
				if (item.getName().toLowerCase().contains(query))
				{
					results.computeIfAbsent(item.getName(), k -> new LinkedHashMap<>())
						.merge(member.getName(), (long) item.getQuantity(), Long::sum);
				}
			}
		}

		results.forEach((item, owners) ->
		{
			final JPanel box = resultBox();
			final JLabel title = new JLabel(item);
			title.setFont(FontManager.getRunescapeBoldFont());
			box.add(title);
			owners.forEach((owner, quantity) -> box.add(smallLabel(owner + ": " + String.format("%,d", quantity))));
			content.add(box);
		});

		if (results.isEmpty())
		{
			final JPanel box = resultBox();
			box.add(smallLabel("No matching items."));
			content.add(box);
		}

		// So a missing name isn't mistaken for not having the item
		if (!notSharing.isEmpty())
		{
			final JPanel box = resultBox();
			box.add(smallLabel("<html>Not sharing items: " + String.join(", ", notSharing) + "</html>"));
			content.add(box);
		}
	}

	/** Everything a member has on them, including what's inside a rune pouch or quiver */
	private static List<Slot> carried(Member member)
	{
		final List<Slot> items = new ArrayList<>();
		if (member.getEquipment() != null)
		{
			items.addAll(member.getEquipment());
		}
		if (member.getInventory() != null)
		{
			items.addAll(member.getInventory());
		}
		items.removeIf(Objects::isNull);

		// The game remembers what's in these even when they're banked, so check they're carried
		final boolean hasPouch = items.stream().anyMatch(PartyHudPanel::isRunePouch);
		final boolean hasQuiver = items.stream().anyMatch(PartyHudPanel::isQuiver);
		if (hasPouch && member.getRunePouch() != null)
		{
			member.getRunePouch().stream().filter(Objects::nonNull).forEach(items::add);
		}
		if (hasQuiver && member.getQuiver() != null)
		{
			items.add(member.getQuiver());
		}
		return items;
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

	private static JPanel resultBox()
	{
		final JPanel box = new JPanel(new GridLayout(0, 1, 0, 2));
		box.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		box.setBorder(boxBorder());
		return box;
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
