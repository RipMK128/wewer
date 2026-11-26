package com.mythicpowers.power;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.potion.PotionEffectType;

import static com.mythicpowers.power.AbilitySpec.ab;
import static com.mythicpowers.power.Archetype.*;
import static com.mythicpowers.power.Rarity.*;
import static com.mythicpowers.power.Status.*;

/**
 * All 29 powers. Most have 2 abilities + 1 ultimate + 1 passive. The three VOIDBORN powers
 * (Void, Eclipse, StrikeDown) have 4 abilities + 1 ultimate + 1 passive.
 * ab(name, description, archetype, cooldownSec, damageHP, radius, range, duration/count, status)
 */
public enum Power {

    // ======================== THE ORIGINAL EIGHT ========================

    VOID("Void", VOIDBORN, Material.ECHO_SHARD, "◈", "erased from existence",
            "The hungry nothing that was here before the stars. The first of the Voidborn: five abilities, and an ultimate that hangs a black hole over the battlefield.",
            Theme.of(0x7A2CFF, 0x14002B, 0xD6A8FF, Material.BLACK_CONCRETE, Material.PURPLE_STAINED_GLASS, "◈⟡✧◇⊘◬",
                    Sound.BLOCK_END_PORTAL_FRAME_FILL, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE),
            Passive.special("Voidwalker", "You never take fall damage.", Passive.Special.NO_FALL),
            ab("Rift Lance", "Tear a twin lance of pure nothingness through space, piercing every foe in its path and leaving a wound in reality behind.", BEAM, 6, 6, 1.5, 32, 0, SLOW),
            ab("Null Gate", "Step through a rift in reality. Space implodes where you leave and detonates where you arrive.", BLINK, 8, 6, 4, 20, 0, BLIND),
            ab("Oblivion Swarm", "Release five hunting fragments of the void that seek out enemies and burst into darkness.", ORB, 10, 3.5, 3, 34, 5, DARKNESS),
            ab("Unmaking", "Brand up to five enemies. A moment later the void tears them out of existence and silences their powers.", MARK, 14, 8, 0, 24, 30, SILENCE),
            ab("Event Horizon", "Rise above the battlefield and open a black hole in the sky. It drags everything in, void lightning tears the ground apart, then it collapses in a cataclysmic explosion.", OBLIVION, 100, 1.5, 10, 0, 120, SLOW)),

    STRIKEDOWN("StrikeDown", VOIDBORN, Material.MACE, "⚡", "struck down from the heavens",
            "Void's abyss and Eclipse's fire, bound together by the storm. The mightiest of the Voidborn: five abilities, a black hole and a black sun in one ultimate, and meteors that fall on every enemy within 100 blocks.",
            Theme.of(0xFFD21F, 0x7A2CFF, 0xFF8A1F, Material.GOLD_BLOCK, Material.YELLOW_STAINED_GLASS, "⚡◈◉ϟ✦",
                    Sound.ITEM_TRIDENT_THUNDER, Sound.ENTITY_LIGHTNING_BOLT_THUNDER),
            Passive.effects("Stormborn", "Permanent Speed II, Fire Resistance and Strength II, and like Void you never take fall damage.",
                    Passive.Special.NO_FALL,
                    new Passive.Buff(PotionEffectType.SPEED, 1),
                    new Passive.Buff(PotionEffectType.FIRE_RESISTANCE, 0),
                    new Passive.Buff(PotionEffectType.STRENGTH, 1)),
            ab("Smite", "Call a bolt down on the enemy in your sights. It leaps between up to six foes, striking each one down.", CHAIN, 4.5, 7, 9, 32, 6, SLOW),
            ab("Skybreaker", "Leap up into the storm and come crashing down where you look like a thunderbolt, blasting every enemy around you into the air.", LEAP, 6, 7, 5.5, 26, 0, KNOCKUP),
            ab("Mace of Heaven", "Hurl a mace of living lightning. It smashes through every enemy on its way out, flies back to your hand and smashes them again, silencing their powers.", BOOMERANG, 7, 6.5, 2.8, 26, 0, SILENCE),
            ab("Thunderhead", "Call a storm cloud down where you look. For 5 seconds it hurls lightning at the two closest enemies every half second.", TOTEM, 12, 3.2, 10, 26, 100, SLOW),
            ab("Wrath of Heaven", "Rise into the storm as Void's black hole and Eclipse's black sun circle each other in the sky. Lightning strikes down everything around you, meteors fall on every enemy within 100 blocks, then the two collide in one colossal blast.", JUDGEMENT, 80, 3.5, 13, 100, 120, SLOW)),

    NULL("Null", LEGENDARY, Material.STRUCTURE_VOID, "∅", "nullified",
            "Not darkness, not light: the absence of everything. Null deletes power and leaves only silence behind.",
            Theme.of(0xF2F2F2, 0x2A2A2A, 0x3DFFD8, Material.WHITE_CONCRETE, Material.LIGHT_GRAY_STAINED_GLASS, "∅⌀Ø⊘",
                    Sound.BLOCK_BEACON_DEACTIVATE, Sound.BLOCK_CONDUIT_DEACTIVATE),
            Passive.effect("Unwritten", "Permanent Resistance I.", PotionEffectType.RESISTANCE, 0),
            ab("Zero Point", "Brand up to five enemies in front of you. A moment later their existence is set to zero, silencing their powers.", MARK, 13, 7, 0, 20, 30, SILENCE),
            ab("Static Erasure", "Release a crescent of static that erases everything it passes through.", WAVE, 9, 5, 3, 16, 1, WEAKNESS),
            ab("Absolute Null", "Collapse an area into a null field. Enemies inside are trapped, silenced and slowly deleted.", PRISON, 75, 1.8, 6, 22, 80, SILENCE)),

    LIGHT("Light", EPIC, Material.GLOWSTONE_DUST, "✦", "purified",
            "Blinding radiance given form. Light strikes from afar and passes judgement on all beneath it.",
            Theme.of(0xFFF3B0, 0xFFC93C, 0xFFFFFF, Material.PEARLESCENT_FROGLIGHT, Material.YELLOW_STAINED_GLASS, "✦✧☀✶",
                    Sound.BLOCK_BEACON_ACTIVATE, Sound.BLOCK_AMETHYST_BLOCK_CHIME),
            Passive.effect("Radiance", "Permanent night vision.", PotionEffectType.NIGHT_VISION, 0),
            ab("Sunlance", "Fire a searing lance of light that reveals everything it pierces.", BEAM, 7, 5, 1.2, 28, 0, GLOW),
            ab("Aegis of Light", "Raise a wall of holy light in front of you for 5 seconds. Enemies who touch it are blinded and thrown back, and arrows bounce off it.", WALL, 13, 5, 4.5, 4, 100, BLIND),
            ab("Judgement", "Call down a storm of radiant spears from the heavens upon the target area.", RAIN, 75, 3, 7, 28, 70, GLOW)),

    DARK("Dark", EPIC, Material.WITHER_ROSE, "☽", "consumed",
            "The crimson dark that hunts. Dark withers its prey and smothers the light around them.",
            Theme.of(0xC41E3A, 0x1A0008, 0x5C0A1E, Material.POLISHED_BLACKSTONE, Material.RED_STAINED_GLASS, "☽✠✟☾",
                    Sound.ENTITY_WITHER_SHOOT, Sound.ENTITY_WITHER_BREAK_BLOCK),
            Passive.effect("Night Hunter", "Permanent Haste I.", PotionEffectType.HASTE, 0),
            ab("Blood Crescent", "Hurl a blood-red crescent that cuts through every enemy on its way out, then curves back to your hand and cuts them again, smothering them in darkness.", BOOMERANG, 9, 4.5, 2.2, 20, 0, DARKNESS),
            ab("Shackles of Night", "Chain the enemy you look at to yourself for 3 seconds. The chain withers them, and if they try to run it drags them back.", TETHER, 14, 1.6, 3, 20, 60, WITHER),
            ab("Blood Moon", "Raise a blood moon over the battlefield. For 6 seconds it strikes the three closest enemies beneath it with crimson lightning every half second.", TOTEM, 80, 3.2, 10, 22, 120, WITHER)),

    SHADOW("Shadow", RARE, Material.PHANTOM_MEMBRANE, "◐", "swallowed by shadow",
            "Swift and unseen. Shadow strikes from angles no one is watching.",
            Theme.of(0x6E6E8C, 0x0E0E14, 0xB9B9D6, Material.GRAY_CONCRETE, Material.TINTED_GLASS, "◐◑◒◓",
                    Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, Sound.ENTITY_PLAYER_ATTACK_SWEEP),
            Passive.effect("Shadowstep", "Permanent Speed I.", PotionEffectType.SPEED, 0),
            ab("Shade Double", "Melt into the shadows and turn invisible. A shadow double of you runs on ahead and bursts when an enemy reaches it or after 2 seconds, blinding everyone nearby.", DECOY, 9, 5.5, 3.5, 10, 40, BLIND),
            ab("Silhouette Strike", "Vanish and reappear where you are looking, tearing into nearby enemies.", BLINK, 10, 5, 3, 15, 0, WEAKNESS),
            ab("Thousand Shades", "Summon orbiting shadow blades that shred everything around you.", AURA, 60, 2, 4.5, 0, 120, BLIND)),

    ECLIPSE("Eclipse", VOIDBORN, Material.SUNFLOWER, "◉", "eclipsed",
            "When the moon devours the sun. A Voidborn power that outshines Void itself: five abilities, the corona's fire in every blow, and an ultimate that hangs a burning black sun over the battlefield.",
            Theme.of(0xFF8A1F, 0x0B0B0B, 0xFFE3A3, Material.BLACK_CONCRETE, Material.ORANGE_STAINED_GLASS, "◉☉◯●",
                    Sound.BLOCK_BEACON_POWER_SELECT, Sound.ENTITY_GENERIC_EXPLODE),
            Passive.effect("Corona", "The corona burns in your blows: permanent Strength I.", PotionEffectType.STRENGTH, 0),
            ab("Coronal Ray", "Pour a ray of corona fire out of your hands for 1.5 seconds. It follows your aim, pierces every foe in its path and sets them ablaze.", RAY, 7, 1.6, 1.8, 36, 30, BURN),
            ab("Moonshadow", "Vanish into the moon's shadow and leave a burning double of yourself behind. It walks on without you and explodes when an enemy gets close or after 2 seconds, blinding everyone around it.", DECOY, 8, 7, 4.5, 12, 40, BLIND),
            ab("Corona Ring", "Unleash the burning corona in a ring around you, setting every nearby enemy ablaze.", NOVA, 9, 7, 6.5, 0, 0, BURN),
            ab("Totality", "Hang a miniature eclipse where you look. It drags enemies in, blinds them and scorches them with every pulse before it collapses.", SINGULARITY, 13, 2, 5.5, 24, 60, BLIND),
            ab("Black Sun", "Rise into the sky and become the eclipse. A burning black sun sweeps the ground with corona flares, its pulses throw everyone back, then it explodes like a dying star.", CORONA, 90, 2, 12, 0, 140, BURN)),

    ASTRAL("Astral", LEGENDARY, Material.NETHER_STAR, "✶", "scattered across the stars",
            "Power drawn from the constellations. Astral bends starlight into bolts, chains and meteors.",
            Theme.of(0x7FDBFF, 0x3D2C8D, 0xFFFFFF, Material.AMETHYST_BLOCK, Material.LIGHT_BLUE_STAINED_GLASS, "✶✷✸✹",
                    Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE),
            Passive.special("Starborne", "You drift down like starlight and never take fall damage.", Passive.Special.NO_FALL),
            ab("Starfall Bolt", "Launch a seeking star that explodes into stardust.", ORB, 8, 6, 3.5, 30, 1, GLOW),
            ab("Constellation", "Link enemies with starlight; the bolt leaps between up to five foes.", CHAIN, 12, 5, 7, 24, 5, SLOW),
            ab("Meteor Storm", "Tear meteors out of the sky and slam them into the target area.", RAIN, 80, 3.5, 7, 28, 70, KNOCKUP)),

    CHAOS("Chaos", MYTHIC, Material.END_CRYSTAL, "✺", "torn apart by chaos",
            "Pure, unpredictable entropy. Chaos never looks the same twice and curses everything it touches.",
            new Theme(0xFF1F5A, 0x00F0FF, 0xFFD000, Material.MAGENTA_GLAZED_TERRACOTTA, Material.MAGENTA_STAINED_GLASS, "✺✹☄✷",
                    Sound.ENTITY_EVOKER_CAST_SPELL, Sound.ENTITY_FIREWORK_ROCKET_BLAST, Theme.Mode.CHAOTIC),
            Passive.effect("Entropy", "Permanent Haste II.", PotionEffectType.HASTE, 1),
            ab("Entropy Bolt", "A crackling bolt of chaos that jumps between four enemies, scrambling their senses.", CHAIN, 9, 5, 7, 22, 4, NAUSEA),
            ab("Paradox Wave", "Release a wave of broken physics that flings enemies into the air.", WAVE, 11, 6, 3.5, 18, 1, LEVITATE),
            ab("Pandemonium", "Reality shatters. Chaotic strikes rain across a huge area, each carrying a random curse.", CATACLYSM, 90, 4, 10, 0, 90, RANDOM)),

    // ======================== TWENTY MORE ========================

    INFERNO("Inferno", COMMON, Material.BLAZE_POWDER, "♨", "incinerated",
            "Living wildfire. Inferno sets the world ablaze and leaves nothing but ash.",
            Theme.of(0xFF5A00, 0xFFB000, 0x8B0000, Material.MAGMA_BLOCK, Material.ORANGE_STAINED_GLASS, "♨✹✦",
                    Sound.ITEM_FIRECHARGE_USE, Sound.ENTITY_BLAZE_SHOOT),
            Passive.effect("Heatproof", "Permanent fire resistance.", PotionEffectType.FIRE_RESISTANCE, 0),
            ab("Flame Lance", "Fire a lance of white-hot flame that ignites everything it pierces.", BEAM, 7, 5, 1.2, 24, 0, BURN),
            ab("Flamethrower", "Breathe a roaring stream of fire for 2.5 seconds. It follows your aim and burns everything in front of you.", RAY, 12, 1.1, 1.4, 10, 50, BURN),
            ab("Hellstorm", "Rain molten meteors upon the target area.", RAIN, 75, 3, 7, 26, 70, BURN)),

    FROST("Frost", COMMON, Material.BLUE_ICE, "❄", "shattered",
            "The bite of eternal winter. Frost slows, freezes and shatters.",
            Theme.of(0xA8E6FF, 0xFFFFFF, 0x3FA9F5, Material.BLUE_ICE, Material.LIGHT_BLUE_STAINED_GLASS, "❄❅❆✻",
                    Sound.ENTITY_PLAYER_HURT_FREEZE, Sound.BLOCK_GLASS_BREAK),
            Passive.effect("Permafrost Skin", "Permanent Resistance I.", PotionEffectType.RESISTANCE, 0),
            ab("Glacial Shard", "Hurl a spinning shard of ice that shatters into a freezing burst.", ORB, 8, 6, 3, 28, 1, FREEZE),
            ab("Frost Nova", "Blast freezing air outward, frostbiting all nearby enemies.", NOVA, 12, 5, 5, 0, 0, FREEZE),
            ab("Absolute Zero", "Freeze an entire area solid. Enemies inside are locked in place and slowly shattered.", PRISON, 70, 1.6, 6, 20, 80, FREEZE)),

    TEMPEST("Tempest", RARE, Material.LIGHTNING_ROD, "ϟ", "struck down",
            "The fury of the storm. Tempest moves like lightning and strikes like thunder.",
            Theme.of(0x9BE7FF, 0x2D5BFF, 0xFFFFFF, Material.LIGHT_BLUE_CONCRETE, Material.CYAN_STAINED_GLASS, "ϟ⚡✧",
                    Sound.ITEM_TRIDENT_THUNDER, Sound.ENTITY_LIGHTNING_BOLT_IMPACT),
            Passive.effect("Charged", "Permanent Speed I.", PotionEffectType.SPEED, 0),
            ab("Arc Lightning", "A bolt of lightning that arcs between up to four enemies.", CHAIN, 9, 5, 7, 24, 4, SLOW),
            ab("Thunder Step", "Become lightning and dash forward, launching enemies you pass.", DASH, 8, 5, 2.4, 10, 0, KNOCKUP),
            ab("Storm Lord", "Rise into the sky and call a relentless lightning storm down on the area.", CATACLYSM, 85, 3.5, 9, 0, 80, SLOW)),

    BLOOD("Blood", RARE, Material.REDSTONE, "✚", "drained dry",
            "Every heartbeat is a weapon. Blood steals life from its enemies to fuel its own.",
            Theme.of(0xD0002A, 0x4A000E, 0xFF5C7A, Material.REDSTONE_BLOCK, Material.RED_STAINED_GLASS, "✚♱☩✟",
                    Sound.ENTITY_WARDEN_HEARTBEAT, Sound.ENTITY_PLAYER_HURT_SWEET_BERRY_BUSH),
            Passive.special("Bloodlust", "Killing an enemy heals you for 2❤.", Passive.Special.HEAL_ON_KILL),
            ab("Hemorrhage", "Slash a crescent of blood forward, stealing life from everyone it cuts.", WAVE, 9, 5, 3, 15, 1, LIFESTEAL),
            ab("Crimson Brand", "Brand enemies in front of you; their blood bursts out and flows back to you.", MARK, 13, 6, 0, 18, 30, LIFESTEAL),
            ab("Sanguine Maelstrom", "Create a whirlpool of blood that drags enemies in and drains them.", SINGULARITY, 75, 1.6, 6.5, 22, 90, LIFESTEAL)),

    VERDANT("Verdant", COMMON, Material.OAK_SAPLING, "❦", "overgrown",
            "The patient wrath of the forest. Verdant binds, poisons and buries its enemies.",
            Theme.of(0x3DDC5A, 0x0F6B2A, 0xC6FF7A, Material.MOSS_BLOCK, Material.LIME_STAINED_GLASS, "❦❧✿❀",
                    Sound.BLOCK_GRASS_BREAK, Sound.BLOCK_CHORUS_FLOWER_GROW),
            Passive.special("Photosynthesis", "Regeneration I while standing in sunlight.", Passive.Special.PHOTOSYNTHESIS),
            ab("Strangling Vine", "A thorned vine latches onto the enemy you look at for 3 seconds, poisoning them and dragging them back if they run. Then it snaps and lashes everyone around them.", TETHER, 11, 1.5, 2.5, 16, 60, POISON),
            ab("Bramble Snare", "Plant a snare of brambles where you look. It hides for 15 seconds, and when an enemy steps close it snaps shut, rooting them and dragging everyone nearby into the middle.", TRAP, 12, 5, 3, 20, 300, ROOT),
            ab("Wrath of the Grove", "Five lines of ancient roots erupt from the ground in a wide fan.", ERUPTION, 60, 7, 2.2, 18, 5, KNOCKUP)),

    TIDAL("Tidal", COMMON, Material.HEART_OF_THE_SEA, "≋", "drowned",
            "The unstoppable weight of the ocean. Tidal crashes over enemies and drags them under.",
            Theme.of(0x1E90FF, 0x00CED1, 0xE0FFFF, Material.SEA_LANTERN, Material.LIGHT_BLUE_STAINED_GLASS, "≋∿≈",
                    Sound.ENTITY_GENERIC_SPLASH, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED),
            Passive.effect("Child of the Sea", "Permanent Conduit Power.", PotionEffectType.CONDUIT_POWER, 0),
            ab("Surge", "Dissolve into a rushing surge of water and crash back together where you look, slowing everyone around you.", BLINK, 9, 5, 3.5, 16, 0, SLOW),
            ab("Maelstrom", "Open a swirling whirlpool that pulls enemies in.", SINGULARITY, 17, 1.3, 4.5, 20, 50, SLOW),
            ab("Tsunami", "Send three crushing walls of water rolling over your enemies.", WAVE, 60, 5, 6, 24, 3, KNOCKUP)),

    TERRA("Terra", COMMON, Material.DRIPSTONE_BLOCK, "▲", "crushed",
            "The strength of the mountains. Terra shakes the earth and buries its foes in stone.",
            Theme.of(0xC2A27A, 0x5C4033, 0xE8D5B0, Material.DRIPSTONE_BLOCK, Material.COBBLED_DEEPSLATE, "▲◆■",
                    Sound.ENTITY_IRON_GOLEM_ATTACK, Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR),
            Passive.effect("Bedrock Body", "Permanent Resistance I.", PotionEffectType.RESISTANCE, 0),
            ab("Earthen Wall", "Raise a wall of stone light in front of you for 5 seconds. Enemies who touch it are slowed and thrown back, and arrows bounce off it.", WALL, 14, 4, 4, 4, 100, SLOW),
            ab("Earthshaker", "Leap high into the air and slam into the ground where you look, launching everyone around you skyward.", LEAP, 12, 6, 5, 14, 0, KNOCKUP),
            ab("Monolith", "Raise a towering monolith where you look. For 6 seconds it hurls stone at the three closest enemies every half second.", TOTEM, 65, 3, 9, 20, 120, SLOW)),

    GALE("Gale", COMMON, Material.FEATHER, "༄", "blown away",
            "The untamed sky. Gale is the fastest power alive and scatters enemies like leaves.",
            Theme.of(0xE8FFF7, 0x8FE3C8, 0xFFFFFF, Material.WHITE_STAINED_GLASS, Material.GLASS, "༄≈∿",
                    Sound.ENTITY_PHANTOM_FLAP, Sound.ENTITY_ENDER_DRAGON_FLAP),
            Passive.effect("Tailwind", "Permanent Speed II.", PotionEffectType.SPEED, 1),
            ab("Cyclone Dash", "Ride a cyclone forward, flinging enemies into the air.", DASH, 6, 4, 2.5, 10, 0, KNOCKUP),
            ab("Wind Blade", "Throw a spinning blade of wind. It slices every enemy on its way out, then whirls back to you and slices them again, flinging them into the air.", BOOMERANG, 8, 4, 2.2, 16, 0, KNOCKUP),
            ab("Eye of the Storm", "Wrap yourself in a raging cyclone of wind blades.", AURA, 60, 2, 5, 0, 120, LEVITATE)),

    CHRONO("Chrono", MYTHIC, Material.CLOCK, "⌛", "erased from the timeline",
            "Master of the second hand. Chrono freezes time, rewinds mistakes and strikes before you can blink.",
            Theme.of(0xFFC857, 0x2EC4B6, 0xFFF4D6, Material.GOLD_BLOCK, Material.YELLOW_STAINED_GLASS, "⌛ⅫⅢⅥⅨ",
                    Sound.BLOCK_BELL_RESONATE, Sound.BLOCK_NOTE_BLOCK_BELL),
            Passive.effect("Quickened", "Permanent Haste II.", PotionEffectType.HASTE, 1),
            ab("Second Hand", "Fire a needle of frozen time that pierces and slows everything in its path.", BEAM, 7, 5, 1.2, 26, 0, SLOW),
            ab("Rewind", "Snap back to where you were 3 seconds ago, restoring the health you had then and damaging enemies you leave behind.", REWIND, 18, 5, 3.5, 0, 60, SLOW),
            ab("Stopped World", "Stop time in a large area. Enemies inside are frozen in place and torn apart by the stillness.", PRISON, 85, 1.6, 8, 20, 80, ROOT)),

    GRAVITY("Gravity", EPIC, Material.ANVIL, "⊗", "crushed under their own weight",
            "The one force nothing escapes. Gravity pulls, crushes and devours.",
            Theme.of(0xA45CFF, 0x1C1C3C, 0xE0C3FF, Material.CRYING_OBSIDIAN, Material.PURPLE_STAINED_GLASS, "⊗⊕⊙",
                    Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, Sound.BLOCK_ANVIL_LAND),
            Passive.special("Featherfall", "You never take fall damage.", Passive.Special.NO_FALL),
            ab("Graviton Slam", "Leap into the air and come down with your weight multiplied, crushing the ground where you look and dragging everyone around into the crater.", LEAP, 11, 6, 5.5, 16, 0, PULL),
            ab("Gravity Well", "Plant a well of gravity where you look. It waits for 15 seconds, and when an enemy steps close it collapses, crushing and slowing everyone nearby and pulling them into the middle.", TRAP, 13, 7, 4, 22, 300, SLOW),
            ab("Singularity", "Create a black hole that devours everything around it before exploding.", SINGULARITY, 80, 1.8, 7.5, 22, 100, SLOW)),

    SOUL("Soul", RARE, Material.SOUL_LANTERN, "☠", "reaped",
            "The ferryman's lantern. Soul hunts with wisps and tears the spirit from the body.",
            Theme.of(0x5CE1E6, 0x10313A, 0xBFFCFF, Material.SOUL_LANTERN, Material.CYAN_STAINED_GLASS, "☠✝⚚",
                    Sound.PARTICLE_SOUL_ESCAPE, Sound.ENTITY_VEX_CHARGE),
            Passive.effect("Spirit Sight", "Permanent night vision.", PotionEffectType.NIGHT_VISION, 0),
            ab("Wisp", "Release a hunting wisp that seeks out enemies and bursts.", ORB, 8, 6, 3, 30, 1, WEAKNESS),
            ab("Soul Siphon", "Hook the soul of the enemy you look at for 3 seconds. Their life flows back into you every half second, and the link drags them back if they run.", TETHER, 12, 1.6, 3, 18, 60, LIFESTEAL),
            ab("Soul Lantern", "Hang the ferryman's lantern where you look. For 6 seconds it reaps the three closest enemies with spectral bolts every half second.", TOTEM, 65, 2.6, 9, 20, 120, WITHER)),

    CRYSTAL("Crystal", RARE, Material.AMETHYST_CLUSTER, "❖", "crystallized",
            "Beauty sharp enough to kill. Crystal grows spikes, cages and razor shards.",
            Theme.of(0xE58CFF, 0x7B3FD1, 0xFFE6FF, Material.AMETHYST_BLOCK, Material.PINK_STAINED_GLASS, "❖◆◇",
                    Sound.BLOCK_AMETHYST_CLUSTER_PLACE, Sound.BLOCK_AMETHYST_CLUSTER_BREAK),
            Passive.effect("Hardened", "Permanent Resistance I.", PotionEffectType.RESISTANCE, 0),
            ab("Prism Spike", "Crystal spikes burst from the ground in a line.", ERUPTION, 11, 6, 1.8, 15, 1, SLOW),
            ab("Crystal Rampart", "Grow a wall of living crystal in front of you for 6 seconds. Enemies who touch it are cut, weakened and thrown back, and arrows bounce off it.", WALL, 13, 4.5, 4, 4, 120, WEAKNESS),
            ab("Crystal Cage", "Encase an area in living crystal, trapping and grinding down enemies inside.", PRISON, 70, 1.7, 6, 20, 80, ROOT)),

    VENOM("Venom", COMMON, Material.SPIDER_EYE, "☣", "dissolved",
            "Corrosive and relentless. Venom eats through armor, flesh and bone alike.",
            Theme.of(0x9CFF2E, 0x1F5A2E, 0xE6FF66, Material.SLIME_BLOCK, Material.LIME_STAINED_GLASS, "☣☠✣",
                    Sound.ENTITY_SLIME_SQUISH, Sound.ENTITY_PUFFER_FISH_STING),
            Passive.special("Antitoxin", "You are immune to poison.", Passive.Special.POISON_IMMUNE),
            ab("Contagion", "Infect the enemy in your sights with a plague that leaps from body to body, poisoning up to four enemies.", CHAIN, 8, 4.5, 6, 20, 4, POISON),
            ab("Molt", "Shed your skin and turn invisible. The toxic husk you leave behind bursts when an enemy comes close or after 2.5 seconds, poisoning everyone around it.", DECOY, 13, 6, 4, 0, 50, POISON),
            ab("Plague Storm", "Rise above a toxic sigil and let the plague rain down. Bolts of acid strike everything around where you stood, then the storm bursts.", CATACLYSM, 75, 3, 8, 0, 70, POISON)),

    ARCANE("Arcane", EPIC, Material.ENCHANTED_BOOK, "ᚨ", "unwritten",
            "The raw language of magic. Arcane writes runes into reality and detonates them.",
            Theme.of(0x8F5CFF, 0x00BFFF, 0xFF8CFF, Material.LAPIS_BLOCK, Material.BLUE_STAINED_GLASS, "ᚠᚢᚦᚨᚱᚲᚷᚹ",
                    Sound.ENTITY_ILLUSIONER_CAST_SPELL, Sound.BLOCK_ENCHANTMENT_TABLE_USE),
            Passive.special("Spellweaver", "All your cooldowns are 15% shorter.", Passive.Special.COOLDOWN_REDUCTION),
            ab("Arcane Missiles", "Fire three homing arcane missiles in quick succession.", ORB, 8, 3, 2.5, 28, 3, GLOW),
            ab("Runic Seal", "Seal enemies with a rune that detonates and silences them.", MARK, 13, 7, 0, 20, 30, SILENCE),
            ab("Grand Ritual", "Inscribe a vast ritual circle that bombards everything inside it.", CATACLYSM, 85, 3.5, 9, 0, 80, WEAKNESS)),

    NEBULA("Nebula", EPIC, Material.DRAGON_BREATH, "✹", "scattered into stardust",
            "The birthplace of stars. Nebula drifts in clouds of cosmic dust and ends in a supernova.",
            Theme.of(0xFF6EC7, 0x7B2FF7, 0x00E5FF, Material.MAGENTA_STAINED_GLASS, Material.PURPLE_STAINED_GLASS, "✹✧✦",
                    Sound.ENTITY_EVOKER_PREPARE_SUMMON, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE),
            Passive.special("Weightless", "Weightless as cosmic dust: you never take fall damage.", Passive.Special.NO_FALL),
            ab("Cosmic Dust", "Sweep a glittering cloud of cosmic dust forward, blinding enemies.", WAVE, 9, 5, 3.5, 16, 1, BLIND),
            ab("Comet Trail", "Become a comet and streak forward, leaving a trail of starlight that reveals everyone you pass.", DASH, 9, 5, 2.5, 11, 0, GLOW),
            ab("Supernova", "Become a dying star and explode with catastrophic force.", NOVA, 70, 10, 10, 0, 0, BURN)),

    PHOENIX("Phoenix", LEGENDARY, Material.FIRE_CHARGE, "❂", "reduced to ashes",
            "The firebird that cannot die. Phoenix dives from the sky and rises again from its own ashes.",
            Theme.of(0xFF7B00, 0xFFD000, 0xFF2E00, Material.SHROOMLIGHT, Material.ORANGE_STAINED_GLASS, "❂✹✦",
                    Sound.ENTITY_ENDER_DRAGON_FLAP, Sound.ITEM_FIRECHARGE_USE),
            Passive.special("Rebirth", "Once every 5 minutes, survive a killing blow and rise from the ashes.", Passive.Special.REBIRTH),
            ab("Firewing Dash", "Dash forward on wings of flame, burning everything you pass.", DASH, 7, 5, 2.5, 10, 0, BURN),
            ab("Firebird Dive", "Spread your wings, soar into the sky and dive onto the spot you are looking at in a blast of fire.", LEAP, 11, 6, 4, 18, 0, BURN),
            ab("Sunfire Ascension", "Soar above a burning sigil and rain phoenix fire across the area.", CATACLYSM, 85, 3.5, 9, 0, 80, BURN)),

    ABYSS("Abyss", LEGENDARY, Material.NAUTILUS_SHELL, "◎", "dragged into the abyss",
            "What waits at the bottom of the ocean. Abyss drags its prey into the crushing dark.",
            Theme.of(0x0AFFE0, 0x001219, 0x00657A, Material.SCULK, Material.CYAN_STAINED_GLASS, "◎⚓≋",
                    Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, Sound.ENTITY_WARDEN_ATTACK_IMPACT),
            Passive.effect("Deep Dweller", "Permanent Dolphin's Grace.", PotionEffectType.DOLPHINS_GRACE, 0),
            ab("Abyssal Tendril", "Lash out with a tendril from the deep that drags enemies toward you.", BEAM, 8, 5, 1.3, 22, 0, PULL),
            ab("Depth Mine", "Sink a pressurised mine where you look. It lurks for 15 seconds, and when an enemy comes close it implodes in crushing darkness, dragging everyone nearby into it.", TRAP, 11, 7, 4, 26, 300, DARKNESS),
            ab("Leviathan's Maw", "Open the jaws of the abyss, swallowing everything nearby.", SINGULARITY, 75, 1.7, 7, 22, 90, DARKNESS)),

    QUANTUM("Quantum", LEGENDARY, Material.ENDER_EYE, "Ψ", "decohered",
            "Everywhere and nowhere at once. Quantum phases through space and entangles its targets.",
            Theme.of(0x00FFA3, 0x0066FF, 0xE6FFF6, Material.LIGHT_BLUE_STAINED_GLASS, Material.LIME_STAINED_GLASS, "Ψψ⟨⟩",
                    Sound.BLOCK_CONDUIT_ACTIVATE, Sound.BLOCK_CONDUIT_ATTACK_TARGET),
            Passive.effect("Superposition", "Permanent Speed I.", PotionEffectType.SPEED, 0),
            ab("Phase Shift", "Phase through space to where you are looking, damaging enemies at the exit point.", BLINK, 8, 5, 3, 18, 0, SLOW),
            ab("Quantum Link", "Entangle yourself with the enemy you look at for 3 seconds. Every half second the link roots and damages them, and it drags them back if they try to run.", TETHER, 11, 1.6, 3, 22, 60, ROOT),
            ab("Particle Beam", "Fire an accelerated beam of particles for 5 seconds. It follows your aim and hits everything in its path with a random curse.", RAY, 75, 1.8, 2, 32, 100, RANDOM)),

    NIGHTMARE("Nightmare", EPIC, Material.WITHER_SKELETON_SKULL, "⚉", "lost in a nightmare",
            "The thing under the bed. Nightmare feeds on fear and traps enemies in endless dreams.",
            Theme.of(0xFF0055, 0x12001A, 0x9B1BA8, Material.CRYING_OBSIDIAN, Material.MAGENTA_STAINED_GLASS, "⚉☾✟",
                    Sound.ENTITY_ENDERMAN_SCREAM, Sound.ENTITY_PHANTOM_BITE),
            Passive.effect("Sleepless", "Permanent night vision.", PotionEffectType.NIGHT_VISION, 0),
            ab("Phantasm", "Vanish into the dark and leave a phantom of yourself behind. It drifts on and bursts into terror when an enemy gets close or after 2.5 seconds, filling everyone nearby with nausea.", DECOY, 12, 6, 4, 8, 50, NAUSEA),
            ab("Night Terror", "Vanish and appear where you look, plunging nearby enemies into darkness.", BLINK, 10, 5, 3, 15, 0, DARKNESS),
            ab("Endless Dream", "Trap an area in a nightmare that enemies cannot wake from.", PRISON, 75, 1.7, 6, 20, 80, DARKNESS)),

    PRISM("Prism", RARE, Material.PRISMARINE_CRYSTALS, "△", "refracted into light",
            "Light split into every colour. Prism dazzles, refracts and never shows the same colour twice.",
            new Theme(0xFF4DFF, 0x4DFFFF, 0xFFFF4D, Material.GLASS, Material.WHITE_STAINED_GLASS, "△▽◇",
                    Sound.BLOCK_NOTE_BLOCK_CHIME, Sound.BLOCK_GLASS_BREAK, Theme.Mode.SPECTRUM),
            Passive.effect("Lightfooted", "Permanent Speed I.", PotionEffectType.SPEED, 0),
            ab("Refraction Beam", "Fire a rainbow beam that blinds everything it passes through.", BEAM, 7, 5, 1.2, 26, 0, BLIND),
            ab("Prism Disc", "Throw a spinning disc of split light. It cuts through every enemy on its way out and again on its way back, leaving them glowing.", BOOMERANG, 10, 4, 2, 18, 0, GLOW),
            ab("Spectrum Ray", "Channel a ray of every colour for 5 seconds. It follows your aim and blinds everything it passes through.", RAY, 60, 1.5, 1.8, 28, 100, BLIND));

    private final String displayName;
    private final Rarity rarity;
    private final Material icon;
    private final String glyph;
    private final String verb;
    private final String lore;
    private final Theme theme;
    private final Passive passive;
    private final AbilitySpec[] abilities;

    Power(String displayName, Rarity rarity, Material icon, String glyph, String verb, String lore,
          Theme theme, Passive passive, AbilitySpec... abilities) {
        this.displayName = displayName;
        this.rarity = rarity;
        this.icon = icon;
        this.glyph = glyph;
        this.verb = verb;
        this.lore = lore;
        this.theme = theme;
        this.passive = passive;
        this.abilities = abilities.clone();
    }

    public String displayName() { return displayName; }
    public Rarity rarity() { return rarity; }
    public Material icon() { return icon; }
    public String glyph() { return glyph; }
    public String verb() { return verb; }
    public String lore() { return lore; }
    public Theme theme() { return theme; }
    public Passive passive() { return passive; }

    /** The ability as written in the code. Use PowerManager.spec(...) for the version with config changes. */
    public AbilitySpec ability(int slot) {
        return abilities[Math.max(1, Math.min(abilities.length, slot)) - 1];
    }

    /** 3 for most powers, 5 for the VOIDBORN powers. The last one is always the ultimate. */
    public int abilityCount() {
        return abilities.length;
    }

    public boolean isUltimate(int slot) {
        return slot == abilities.length;
    }

    private static final Combo[] COMBOS_3 = {
            new Combo(false, 1), new Combo(true, 1), new Combo(true, 2)};
    /** Voidborn powers: F, Shift+F, Shift+F F F, Shift+F F, and F F for the ultimate. */
    private static final Combo[] COMBOS_5 = {
            new Combo(false, 1), new Combo(true, 1), new Combo(true, 3), new Combo(true, 2), new Combo(false, 2)};

    private Combo[] combos() {
        return abilities.length >= 5 ? COMBOS_5 : COMBOS_3;
    }

    /** The key combo for a slot. */
    public Combo combo(int slot) {
        Combo[] c = combos();
        return c[Math.max(1, Math.min(c.length, slot)) - 1];
    }

    /** Most taps any ability uses with (or without) sneak. 1 means the press can fire instantly. */
    public int maxTaps(boolean sneak) {
        int max = 0;
        for (int i = 0; i < Math.min(abilities.length, combos().length); i++) {
            Combo c = combos()[i];
            if (c.sneak() == sneak) max = Math.max(max, c.taps());
        }
        return max;
    }

    /** Which slot a combo casts (exact tap count, else the closest lower one). 0 = none. */
    public int slotFor(boolean sneak, int taps) {
        int best = 0, bestTaps = 0;
        for (int i = 0; i < Math.min(abilities.length, combos().length); i++) {
            Combo c = combos()[i];
            if (c.sneak() != sneak || c.taps() > taps) continue;
            if (c.taps() > bestTaps) {
                bestTaps = c.taps();
                best = i + 1;
            }
        }
        return best;
    }

    public boolean hasArchetype(Archetype type) {
        for (AbilitySpec a : abilities) if (a.type() == type) return true;
        return false;
    }

    public String id() { return name().toLowerCase(); }

    public Component title() {
        return Component.text(glyph + " " + displayName, theme.text())
                .decoration(TextDecoration.BOLD, true)
                .decoration(TextDecoration.ITALIC, false);
    }

    public static Power fromId(String id) {
        if (id == null) return null;
        for (Power p : values()) {
            if (p.name().equalsIgnoreCase(id) || p.displayName.equalsIgnoreCase(id)) return p;
        }
        return null;
    }
}
