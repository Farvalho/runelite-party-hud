# Party HUD

A RuneLite plugin that shows your party's hitpoints, prayer and special attack
as on-screen frames, in the style of World of Warcraft's party frames. It is
display only: the frames are not clickable.

An icon in the top right of a frame shows the member's protection prayer (melee,
missiles or magic). This needs them to be running Party HUD.

It builds on RuneLite's core Party plugin, so join a party from the Party
sidebar and the frames appear. Alt-drag to move them.

The Party HUD sidebar panel shows each member's equipment and inventory. Click a
name to collapse it, hover a rune pouch or quiver
to see what's inside, or search to find who has an item. Items are only visible for members who also run Party HUD
with "Share my items" turned on. It is off by default.

## Layout

Compact mode shrinks each frame to a single hitpoints bar with the member's name.
"Number of columns" arranges frames in a grid for larger groups. Frames fade when
a member is far away, on another floor or on another world. Detecting the world
needs them to be running Party HUD with "Share my world" turned on (off by
default).

## Roadmap

- [x] HUD frames with HP, prayer and spec
- [x] Sidebar panel with each member's equipment and inventory
- [ ] Appearance options: class-style colours, low-HP highlight, compact layout

## Development

Requires JDK 11 or newer.

```sh
./gradlew run
```

To log in to the development client with a Jagex account, see
[Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts).
