# ✦ ElementGems 5.0.1

24 hand-built elemental gems for Paper **26.1.x** (Java 25). Every gem has its own **passive**, two **abilities** and a true **ultimate**, and they all play differently: dashes, bubbles, tornadoes, portals, time stops, black holes, mirror clones, summoned legions, transformations and more. See **[ABILITIES.md](ABILITIES.md)** for every number.

## How it plays

Hold a gem in your **offhand** to channel it. Passives are always on; abilities unlock by tier.

| Input | Action |
|---|---|
| `F` | Ability Ⅰ |
| `Shift` + `F` | Ability Ⅱ *(Tier Ⅱ)* |
| Hold `Shift` ~1s, then `F` | **Ultimate** *(Tier Ⅲ)* — the action bar shows **PRIMED** |
| `/ability 1` · `/ability 2` · `/ultimate` | Same thing via commands |

**Tier Ⅲ awakens** the gem: a floating gem icon and orbit ring crown your head, brighter and faster whenever your ultimate is ready.

## Highlights of the redesign

* **No more potion spam.** Control comes from a custom status engine: *Root, Stun, Silence, Freeze, Stasis, Grounded, Weightless, Crushed, Terror, Vertigo, Bleed, Venom, Rot, Atrophy, Exposed, Embers* — each behaves differently and shows its own visuals.
* **Four roles** — Skirmisher, Controller, Artillery, Vanguard — six gems each.
* **A clean codex GUI** (`/gems menu`): role-sorted gem browser, per-gem detail pages with cooldown columns, a live "your gem" dashboard, controls and recipes.
* **Organised chat**: `/gems help`, `/gems list`, `/gems info <gem>`, `/gems status`, clickable and paged.
* **Real counterplay**: telegraphed hits, rings you can jump over, projectiles you can dodge, silences, cleanses.
* Existing gems keep working: the same item data and the same resource-pack models (`elementgems:gems/<id>_t<tier>[_cracked]`) are used.

## Install

1. Push this repository to GitHub. The included workflow builds `ElementGems.jar` (Actions → *Build ElementGems* → artifact).
2. Drop the jar into `plugins/` on a Paper **26.1.x** server and restart.
3. Optional: WorldGuard / GriefPrevention are respected for the few abilities that place temporary blocks.

## Commands

| Command | |
|---|---|
| `/gems` · `/gems menu` | Open the Element Codex |
| `/gems help [page]` · `list` · `info <gem>` · `status` | Browse and inspect |
| `/ability <1\|2>` · `/ultimate` | Cast |
| `/trust` · `/untrust` · `/trustlist` | Friends your abilities never harm |
| `/toggle <hotkeys\|hud>` | Personal settings |
| `/gems config` · `/gems config <gem>` · `/gems config reset <gem\|all>` | Operator settings GUI (`elementgems.admin`) |
| `/gems give · tier · pristine · allowance · nocooldown · resetcd · reload` | Admin (`elementgems.admin`) |

## Progression

* **Tiers Ⅰ → Ⅲ** via *Ability Upgraders* (diamond + amethyst + ender eye).
* **Pristine −3 … +3** — higher grades cool down faster (−4% each), cracked gems are slower, **−3 = broken**.
* *Energy Bottle*, *Repair Kit*, *Restoration Core* and the *Trader Token* manage a gem's condition.
* Dying to another player costs the gem one tier and one pristine grade; the gem returns on respawn.

## Operator settings GUI — `/gems config`

A Minecraft-options-style screen for operators (`elementgems.admin`). **Every click saves instantly and applies at once, no restart or reload.**

| Category | What you can change |
|---|---|
| **Gems…** | Per gem: **enabled**. Per ability: **enabled**, **cooldown** (seconds), **damage** (% of normal), **duration** (% of normal) |
| **Combat…** | Global damage multiplier, global cooldown multiplier, cast delay, hurt passive mobs |
| **Effects…** | Particle density, awakened halo mode |
| **Controls…** | Server-wide hotkeys, ultimate prime time |
| **World…** | Temporary terrain effects, fail-closed protection |
| **Economy & Limits…** | Gems per player, Elemental Trader prices |

Controls on every value: **left-click** +, **right-click** −, **Shift** for bigger steps, **Q** resets to the default.

* *Damage* scales everything an ability deals: direct hits, damage over time and summon strikes. 0% makes it harmless.
* *Duration* scales status effects (stun, root, freeze, bleed…), self buffs, summons and the main timer of ultimates and zones.
* Per-gem values are stored in `plugins/ElementGems/gems.yml` (only values that differ from the defaults are written). Global values stay in `config.yml`.

## Configuration

`config.yml` is commented. Useful knobs: `combat.damage-multiplier`, `combat.cooldown-multiplier`, `fx.density` (lower it if ultimates lag a busy server), `fx.awakened-halo`, `controls.hotkeys`, `terrain-effects.enabled`.

## Project layout

```
src/main/java/com/elementalgems/
  ElementalGemsPlugin.java   bootstrap, trust, heartbeat
  Commands.java              all commands + tab completion
  core/                      gem model, items, combat, statuses, cooldowns, summons, terrain safety
  fx/                        particle shapes, scripted projectiles, display entities, scheduling
  ui/                        HUD, awakened halo, codex GUI, chat help
  listeners/                 rules, combat routing, hotkeys, death/join/quit
  gems/                      the 24 gems in six themed families
```

Adding a gem is one class: extend `Gem`, pass its metadata and three `Ability` lambdas, and list it in its family's `all()`.
