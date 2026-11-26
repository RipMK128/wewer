# MythicPowers (Paper 1.21.11)

On their first join, a glowing 3D wheel of power icons spins in front of the player. It slows down and lands on 1 of 29 powers,
which then flies into them. Most powers have 2 abilities, 1 ultimate and 1 passive; the three VOIDBORN powers have
4 abilities and an ultimate.
All visuals are custom, with no Minecraft blocks or particles as the main effects. They are drawn with coloured light panels in
each power's exact colours: laser beams, light pillars, spark rings, flashes, ghost silhouettes and glowing floor sigils.
Projectiles, black holes, meteors and orbiting crystals use the power's own custom-textured orb.
The HUD and menus show each player's own keybinds (swap-offhand and sneak), so a player who rebinds F to G sees G.

Every power and ability type has its own custom-textured icon: a black hole, a blood moon, a chronosphere and so on.
These are textured heads, so no resource pack is needed. They show on the spin wheel, in the menus, on the hotbar bar
and inline in chat (`/power list`).

Extra effects:
- A sigil under your feet, a crown of round orbs, a pulse of light and the ability name floating above you on every cast.
- Ultimates fire a pillar of light into the sky, and nearby players see what you cast.
- An X-shaped flash of light shards and a ring of light on every hit, and rings bursting out of every explosion.
- A "soul shatter" with your power's icon rising where you kill a player.
- Glowing orbs of your power (its custom icon) that always circle you: 6 by default, `vfx.aura-orbs` sets how many.
- Sparks of your power's colour drifting up around you and a glowing ring at your feet.

`vfx.intensity` (2.0 by default) sets how many effects every power makes. From 1.8 up, every power also gets extra
layers: twin beams, double implosions and a halo on every cast. `vfx.max-sparks-per-tick` (500 by default) caps how
many flying sparks the whole server makes per tick, so the biggest ultimates (like StrikeDown's finale) don't lag
players. Orbs and sparks are hidden for players who are invisible or vanished (vanish plugins).

You can turn each effect off under `vfx:` in `config.yml`.

## Per-world settings (works with Multiverse-Core)
Admins can turn the whole plugin on or off for each world with `/power settings`:

- `/power settings` lists every world (vanilla and Multiverse) with a clickable **[Turn on] / [Turn off]** button.
- `/power settings disable [world]` turns powers off. With no world name, it uses the world you are standing in.
- `/power settings enable [world]` turns them back on, and `/power settings toggle [world]` switches them.

In a **disabled** world:
- nobody rolls: the first-join spin, `/power`, `/power roll` and `/power reroll` all wait
  until the player is in an enabled world;
- abilities can't be cast, and the F key just swaps hands like normal;
- passives (potion effects, no fall damage, rebirth, poison immunity, heal on kill) are off;
- the cooldown HUD, orbiting orbs and ambient effects don't show;
- kills there don't count toward unlocks, and abilities can't hit anyone standing in it.

Players keep their power. It comes back the moment they walk, portal or `/mv tp` into an enabled world.
The setting is saved by world name in `config.yml` under `disabled-worlds`, so it also works for Multiverse
worlds that aren't loaded yet. MythicPowers loads after Multiverse-Core (`softdepend`) but doesn't need it.

## Settings menu (one menu for everything)
Admins see a **⚙ Server Settings** button in the `/power` menu (also in the Codex). It opens one menu with
**everything**, so nothing needs a command or editing config.yml by hand, and there's no restart:

- **Every setting** in `config.yml`: rolls, rarity chances, unlock kills, damage, protection, cooldowns, ultimates,
  effects, passives, controls, HUD, visual effects, Reverse Card, and a folder for every power. For each power:
  on/off, roll chance (the folder shows the real chance, like "0.033%, about 1 in 3048"), multipliers, visual
  intensity, unlock kills, its passive, and for every ability: on/off, name, damage, cooldown, radius, range,
  duration and the effect it puts on enemies.
- **🌍 Worlds**: click a world to turn powers on or off there (Multiverse worlds too, even ones that aren't loaded).
- **👥 Players**: click an online player to give them a power, reroll it, do a rigged reroll (you pick what the
  wheel lands on), remove it, set their kills, reset their cooldowns or give them Reverse Cards.
- **⟳ Reload config.yml**: after you edited the file by hand.

Admins in a world where powers are off get the settings menu when they type `/power`. `/power config` and
`/power settings` still work and open the same menus.

Settings added in 1.8.0:

| Setting | What it does |
|---|---|
| `powers.<name>.abilities.<slot>.enabled` | Turn a single ability off. Casting it just says it's turned off |
| `powers.<name>.abilities.<slot>.effect` | What the ability does to whoever it hits: NONE, SLOW, ROOT, BLIND, DARKNESS, WITHER, POISON, BURN, FREEZE, LEVITATE, WEAKNESS, NAUSEA, KNOCKUP, PULL, LIFESTEAL, GLOW, SILENCE or RANDOM |
| `powers.<name>.passive.enabled` | Turn a power's passive off (potion effects and specials like no fall damage) |
| `powers.<name>.passive.effects` | The passive's permanent potion effects, like `[SPEED 2, STRENGTH 1]` (2 = level II), `[]` for none |
| `effects.<effect>-seconds` / `-level` | How long each effect lasts and how strong it is (slow, root, blind, darkness, wither, poison, burn, freeze, levitate, weakness, nausea, glow) |
| `effects.knockup-strength` / `pull-strength` | How hard Knock-up launches and Pull drags enemies |
| `vfx.hit-rings` / `cast-crown` / `ambient-sparks` | Turn the rings on hits, the crown of orbs on casts, and the drifting sparks on or off |
| `vfx.aura-orb-size` / `aura-orb-distance` | How big the orbs circling each player are and how far out they fly |
| `roll.strikedown-intro` | Turn StrikeDown's meteor intro on the wheel on or off |

| Item | How to change it |
|---|---|
| 📁 Folder | Click to open |
| On/off | Click to switch |
| Number | Left click +, right click -. Shift+left click opens a number pad: ±0.01 to ±100, reset, or type an exact number |
| Choice (like an ability's effect) | Left click: next option, right click: previous, shift+left click: type it |
| A passive's potion effects | Its own menu: left click a potion effect for +1 level, right click for -1 (0 = off) |
| Unlock kills | Its own menu: the kills each ability needs, +1/-1 per click (shift: ±5) |
| Announced rarities | Its own menu: click a rarity to switch it |
| Text (ability names, the card's item) | Click, then type the new value in chat |
| Anything | Shift+right click resets it to the default |

Every setting says what it does: its comment from your `config.yml`, the plugin's own comment if your file is older
than the setting, or a built-in explanation. Every power and ability setting is explained, including what radius,
range and duration mean for that ability's type (a wall's radius is half its width, a decoy's range is how far it
walks, and so on). Damage also shows hearts, and durations show seconds.
Changes are saved and applied immediately, like `/power reload`.
You can also jump straight to a section with `/power config damage`, or to a power with `/power config power void`.

## Reverse Card (craftable reroll)
A red **⟲ REVERSE CARD ⟳** lets a player reroll their own power. Craft it with 8 netherite ingots around a
nether star (the star the Wither drops):

```
N N N
N ★ N      N = netherite ingot, ★ = nether star
N N N
```

Right-click the card to use it up. A red "REVERSE!" flash plays, then the power wheel spins again. You always get a
different power from the one you had, and your player kills are kept. The card won't work while you're rolling or in
a world where powers are disabled (`/power settings`). If you walk into one during the flash, you get the card back.
It can't be used as paper in other recipes.
Admins can give cards with `/power givecard [player] [amount]`. Settings are under `reroll-card:` in config.yml.
Without a resource pack the card is a glowing piece of paper with a red name. If you add a pack with a real
reverse-card texture, put its number in `reroll-card.custom-model-data`.

## The VOIDBORN powers: Void, Eclipse and StrikeDown
VOIDBORN is the rarity above Mythic (★★★★★★). Each VOIDBORN power is about 1 in 3,000 rolls (0.03%), so about
1 roll in 1,000 lands on one of the three. They are the only powers with **5 abilities**, Void and Eclipse draw 3× the
visual effects of a normal power and StrikeDown the most of all (up to the cap of 10), and each one is stronger than the one before it: Eclipse's abilities hit harder,
reach further and come back faster than Void's, and StrikeDown's beat Eclipse's the same way.

| Power | Passive | Ultimate |
|---|---|---|
| ◈ **Void** | No fall damage | **Event Horizon**: a black hole in the sky drags everyone in while void lightning strikes, then collapses |
| ◉ **Eclipse**, stronger than Void | Strength I | **Black Sun**: a burning black sun whose flares sweep the ground and whose pulses throw everyone back, then it explodes like a dying star. It lasts longer, hits harder and comes back sooner than Event Horizon |
| ⚡ **StrikeDown**, the strongest: Void and Eclipse in one | Speed II, Fire Resistance, Strength II and no fall damage | **Wrath of Heaven**: Void's black hole and Eclipse's black sun circle each other in the sky, lightning strikes down every enemy nearby, meteors fall on every enemy player within 100 blocks, then the two collide in one colossal blast |

Keys for all three: F · Shift+F · Shift+F F F · Shift+F F, and F F for the ultimate. Default unlock kills: 0 / 5 / 10 / 15 / 25.
You can change them under `powers.<name>.unlock-kills`. `power-guide.html` lists every ability with its numbers.

Rolling StrikeDown on the wheel plays its own intro instead of the normal one: two meteors fall out of the sky and
smash the wheel, it explodes, and a huge "⚡ STRIKEDOWN ⚡" appears where it was. StrikeDown players also crackle
with lightning all the time, and lightning slams down onto every hit they land.

StrikeDown's meteors reach as far as its ultimate's range (`powers.strikedown.abilities.5.range`, 100 blocks by
default). Every enemy player in that range (the 40 closest) gets meteors dropped around them. The meteors follow the
same rules as every ability: no damage where PvP is off, in worlds where powers are disabled, or to creative players.
Before 1.6.1 the reach was 1000 blocks. A config.yml that still has 1000 there is changed to 100 automatically; any
other number you set yourself is kept.

Updating from an older version: Eclipse used to be a 3-ability Mythic power. Its old settings in `config.yml` are
replaced with the new ones automatically the first time the new version starts.

## Every power plays differently
No two powers of the same rarity share an ability type (powers of different rarities can). Besides beams, projectiles,
shockwaves, dashes, teleports, vortexes, barrages, chains, prisons, eruptions, auras, marks, cataclysms and waves,
1.6.0 added nine new types:

| Type | What it does | Used by |
|---|---|---|
| Boomerang | Thrown where you look, flies back to you and hits everything both ways | Gale, Prism, Dark, StrikeDown |
| Trap | Hides where you look and springs when an enemy steps close, dragging everyone nearby in | Verdant, Gravity, Abyss |
| Wall | A wall of light in front of you: enemies who touch it are thrown back, arrows bounce off it | Terra, Crystal, Light |
| Tether | Links you to the enemy you look at, hurts them every half second and drags them back if they run | Verdant, Soul, Dark, Quantum |
| Totem | Summons an orb on a stem of light that shoots the closest enemies every half second | Terra, Soul, Dark, StrikeDown |
| Leap | Jump up and slam down where you look, with no fall damage | Terra, Gravity, Phoenix, StrikeDown |
| Ray | A beam you keep pouring out for a few seconds; it follows your aim | Inferno, Prism, Quantum, Eclipse |
| Decoy | You turn invisible and leave a glowing double that explodes | Venom, Shadow, Nightmare, Eclipse |
| Black Sun | Eclipse's ultimate: sweeping corona flares, pulses that throw everyone back, then a supernova | Eclipse |

Updating to 1.6.0: the 35 abilities that changed type got new names and numbers. Their old settings in `config.yml`
(`powers.<power>.abilities.<slot>`) are reset to the new defaults automatically the first time 1.6.0 starts.
Every other setting stays as you had it.

## Config
Every power has its own section under `powers:` in config.yml, filled in automatically. Each section has:
on/off, roll chance, damage and cooldown multipliers, visual-effect intensity, unlock kills, and the name, damage,
cooldown, radius, range and duration of every ability. Global options include `vfx.intensity`, effect durations,
passive settings and worlds where powers are disabled. Apply changes with `/power reload`.
If config.yml has a mistake (like a missing space after `:`), the plugin says so in the console and never saves over
the file. `/power reload` keeps the current settings until the file is fixed. If the server starts with a broken
config.yml, the default settings are used until you fix it and run `/power reload`.

## Controls
| Key | Action |
|---|---|
| **F** (swap hands) | Ability 1 |
| **Shift + F** | Ability 2 (unlocks at 5 player kills) |
| **Shift + double-tap F** | Ultimate (unlocks at 20 player kills) |
| `/power cast 1/2/3` | Same, for keybind mods |

Kill requirements, the double-tap speed and kill-farm protection are set in `config.yml` (`unlock:` and `controls:`).

## Commands
Players need `mythicpowers.use` (everyone has it by default) to cast abilities, roll, open the menu and use Reverse Cards.
Take it away with a permissions plugin to keep someone from using powers.

- `/power` (aliases `/powers`, `/mp`): opens your power menu (abilities, live cooldowns, lock status, passive), or spins if you have no power yet
- `/power list`: every power in chat, only you see it. Hover a power for its full details.
- `/power info`, `/power hud`, `/power roll`
- `/power recipe`: opens a menu showing how to craft the Reverse Card (you can't take anything out of it)
- Admin (`mythicpowers.admin`): `/power reroll [player]`,
  `/power reroll set <player> <power>` (the wheel spins as usual but lands on the power you pick), `/power set <player> <power>`, `/power reset <player>`,
  `/power resetcd [player]`, `/power kills <player> [amount]`, `/power reload`,
  `/power settings [enable|disable|toggle] [world]`, `/power givecard [player] [amount]`, `/power config [section]`

## Damage vs armor
Abilities go through the normal damage event (so claim/region plugins still work). Any damage that armor,
Protection IV or Resistance removed is then put back. With `damage.armor-bypass: 1.0` (the default), full Prot IV netherite
takes the same ability damage as no armor. Lower the value in `config.yml` (for example `0.6`) if that is too strong, or
use `damage.multiplier`.

Every ability hits 1.5× its base damage by default (`damage.multiplier: 1.5`). The protection still stops instant kills:
one hit does at most 5❤ (`damage.protection.max-per-hit: 10`), ability damage beyond 9❤ in 4 seconds is reduced by 70%
(`burst-cap: 18`), and a player above half health can't die to a single hit. Servers updating from before 1.7.0 get
these numbers once, but only for settings still at their old defaults.

## The 29 powers
| Rarity | Powers |
|---|---|
| Voidborn | StrikeDown, Eclipse, Void |
| Mythic | Chaos, Chrono |
| Legendary | Null, Astral, Phoenix, Abyss, Quantum |
| Epic | Light, Dark, Gravity, Arcane, Nebula, Nightmare |
| Rare | Shadow, Tempest, Blood, Soul, Crystal, Prism |
| Common | Inferno, Frost, Verdant, Tidal, Terra, Gale, Venom |
