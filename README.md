# Party HUD

A RuneLite plugin that shows your party's hitpoints, prayer and special attack
as on-screen frames, in the style of World of Warcraft's party frames. It is
display only: the frames are not clickable.

It builds on RuneLite's core Party plugin, so join a party from the Party
sidebar and the frames appear. Alt-drag to move them.

## Roadmap

- [x] HUD frames with HP, prayer and spec
- [ ] Sidebar panel with each member's equipment and inventory
  (via `PartyDataService`; members will need to share that data)
- [ ] Appearance options: class-style colours, low-HP highlight, compact layout

## Development

Requires JDK 11 or newer.

```sh
./gradlew run
```

To log in to the development client with a Jagex account, see
[Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts).
