package com.farvalho.partyhud;

import lombok.EqualsAndHashCode;
import lombok.Value;
import net.runelite.client.party.messages.PartyMemberMessage;

/** Tells the party which world the sender is on, which RuneLite's party data doesn't include */
@Value
@EqualsAndHashCode(callSuper = true)
public class PartyHudWorld extends PartyMemberMessage
{
	int world;
}
