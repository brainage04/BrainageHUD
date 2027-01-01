package io.github.brainage04.brainagehud.legacy;

/** The 1.7 and 1.8 sound registries have no subtitle metadata. Several events share a caption. */
final class LegacySubtitles {
    private LegacySubtitles() {}

    static String caption(String id) {
        if (id.startsWith("minecraft:")) id = id.substring(10);
        if (id.startsWith("music.") || id.startsWith("records.") || id.startsWith("gui.")) return null;
        if (id.startsWith("dig.")) return "Block broken";
        if (id.startsWith("step.") || id.endsWith(".step")) return "Footsteps";
        if (id.startsWith("note.")) return "Note Block plays";
        if (id.startsWith("game.")) {
            if (id.endsWith(".swim")) return "Swimming";
            if (id.endsWith(".splash")) return "Splashing";
            if (id.endsWith(".fall.big")) return "Something fell";
            if (id.endsWith(".fall.small")) return "Something trips";
        }
        switch (id) {
            case "ambient.cave.cave": return "Eerie noise";
            case "ambient.weather.rain": return "Rain falls";
            case "ambient.weather.thunder": return "Thunder roars";
            case "creeper.primed": return "Creeper hisses";
            case "fire.fire": return "Fire crackles";
            case "fire.ignite": return "Flint and Steel click";
            case "fireworks.launch": return "Firework launches";
            case "fireworks.blast": case "fireworks.blast_far":
            case "fireworks.largeBlast": case "fireworks.largeBlast_far": return "Firework blasts";
            case "fireworks.twinkle": case "fireworks.twinkle_far": return "Firework twinkles";
            case "game.hostile.die": case "game.neutral.die": return "Dying";
            case "game.hostile.hurt": case "game.neutral.hurt": return "Something hurts";
            case "game.player.die": return "Player dies";
            case "game.player.hurt": return "Player hurts";
            case "game.potion.smash": return "Bottle breaks";
            case "game.tnt.primed": return "TNT fizzes";
            case "item.fireCharge.use": return "Fireball whooshes";
            case "liquid.lava": case "liquid.lavapop": return "Lava pops";
            case "liquid.water": return "Water flows";
            case "minecart.base": case "minecart.inside": return "Minecart rolls";
            case "mob.bat.idle": case "mob.bat.loop": return "Bat screeches";
            case "mob.bat.takeoff": return "Bat takes off";
            case "mob.blaze.breathe": return "Blaze breathes";
            case "mob.cat.hiss": return "Cat hisses";
            case "mob.cat.hitt": return "Cat hurts";
            case "mob.cat.meow": return "Cat meows";
            case "mob.cat.purr": return "Cat purrs";
            case "mob.cat.purreow": return "Cat begs";
            case "mob.chicken.plop": return "Chicken plops";
            case "mob.chicken.say": return "Chicken clucks";
            case "mob.cow.say": return "Cow moos";
            case "mob.creeper.say": return "Creeper hurts";
            case "mob.enderdragon.end": return "Dragon dies";
            case "mob.enderdragon.growl": return "Dragon growls";
            case "mob.enderdragon.wings": return "Dragon flaps";
            case "mob.endermen.idle": return "Enderman vwoops";
            case "mob.endermen.portal": return "Enderman teleports";
            case "mob.endermen.scream": return "Enderman screams";
            case "mob.endermen.stare": return "Enderman cries out";
            case "mob.ghast.affectionate_scream": case "mob.ghast.scream": return "Ghast hurts";
            case "mob.ghast.charge": case "mob.ghast.fireball": return "Ghast shoots";
            case "mob.ghast.moan": return "Ghast cries";
            case "mob.guardian.attack": return "Guardian shoots";
            case "mob.guardian.curse": return "Elder Guardian curses";
            case "mob.guardian.elder.idle": return "Elder Guardian moans";
            case "mob.guardian.flop": return "Guardian flops";
            case "mob.guardian.idle": return "Guardian moans";
            case "mob.guardian.land.idle": return "Guardian flaps";
            case "mob.horse.angry": case "mob.horse.idle": return "Horse neighs";
            case "mob.horse.armor": return "Horse armor equips";
            case "mob.horse.breathe": return "Horse breathes";
            case "mob.horse.donkey.angry": return "Donkey neighs";
            case "mob.horse.donkey.idle": return "Donkey hee-haws";
            case "mob.horse.gallop": return "Horse gallops";
            case "mob.horse.jump": return "Horse jumps";
            case "mob.horse.land": case "mob.horse.soft": case "mob.horse.wood":
            case "mob.irongolem.walk": return "Footsteps";
            case "mob.horse.leather": return "Saddle equips";
            case "mob.horse.skeleton.idle": return "Skeleton Horse cries";
            case "mob.horse.zombie.idle": return "Zombie Horse cries";
            case "mob.irongolem.throw": return "Iron Golem attacks";
            case "mob.magmacube.big": case "mob.magmacube.jump": case "mob.magmacube.small": return "Magma Cube squishes";
            case "mob.pig.say": return "Pig oinks";
            case "mob.rabbit.hop": return "Rabbit hops";
            case "mob.rabbit.idle": return "Rabbit squeaks";
            case "mob.sheep.say": return "Sheep baahs";
            case "mob.sheep.shear": return "Shears click";
            case "mob.silverfish.kill": return "Silverfish dies";
            case "mob.silverfish.say": return "Silverfish hisses";
            case "mob.skeleton.say": return "Skeleton rattles";
            case "mob.slime.attack": return "Slime attacks";
            case "mob.slime.big": case "mob.slime.small": return "Slime squishes";
            case "mob.spider.say": return "Spider hisses";
            case "mob.villager.haggle": return "Villager trades";
            case "mob.villager.idle": return "Villager mumbles";
            case "mob.villager.no": return "Villager disagrees";
            case "mob.villager.yes": return "Villager agrees";
            case "mob.wither.idle": return "Wither angers";
            case "mob.wither.shoot": return "Wither attacks";
            case "mob.wither.spawn": return "Wither released";
            case "mob.wolf.bark": return "Wolf barks";
            case "mob.wolf.growl": return "Wolf growls";
            case "mob.wolf.howl": return "Wolf howls";
            case "mob.wolf.panting": return "Wolf pants";
            case "mob.wolf.shake": return "Wolf shakes";
            case "mob.wolf.whine": return "Wolf whines";
            case "mob.zombie.infect": return "Zombie infects";
            case "mob.zombie.metal": case "mob.zombie.wood": return "Door shakes";
            case "mob.zombie.remedy": return "Zombie Villager snuffles";
            case "mob.zombie.say": return "Zombie groans";
            case "mob.zombie.unfect": return "Zombie Villager vociferates";
            case "mob.zombie.woodbreak": return "Door breaks";
            case "mob.zombiepig.zpig": return "Zombified Piglin grunts";
            case "mob.zombiepig.zpigangry": return "Zombified Piglin grunts angrily";
            case "mob.zombiepig.zpigdeath": return "Zombified Piglin dies";
            case "mob.zombiepig.zpighurt": return "Zombified Piglin hurts";
            case "portal.portal": return "Portal whooshes";
            case "portal.travel": return "Portal noise fades";
            case "portal.trigger": return "Portal noise intensifies";
            case "random.anvil_break": return "Anvil destroyed";
            case "random.anvil_land": return "Anvil landed";
            case "random.anvil_use": return "Anvil used";
            case "random.bow": return "Arrow fired";
            case "random.bowhit": return "Arrow hits";
            case "random.break": return "Item breaks";
            case "random.burp": return "Burp";
            case "random.chestclosed": return "Chest closes";
            case "random.chestopen": return "Chest opens";
            case "random.click": case "random.wood_click": return "Button clicks";
            case "random.door_close": case "random.door_open": return "Door creaks";
            case "random.drink": return "Sipping";
            case "random.eat": return "Eating";
            case "random.explode": return "Explosion";
            case "random.fizz": return "Fire extinguishes";
            case "random.levelup": return "Player dings";
            case "random.orb": return "Experience gained";
            case "random.pop": return "Item plops";
            case "random.splash": return "Fishing Bobber splashes";
            case "random.successful_hit": return "Player hit";
            case "tile.piston.in": case "tile.piston.out": return "Piston moves";
            default:
                if (id.startsWith("mob.")) {
                    int dot = id.lastIndexOf('.');
                    if (dot > 4) {
                        String mob = mobName(id.substring(4, dot));
                        if (id.endsWith(".death")) return mob + " dies";
                        if (id.endsWith(".hurt") || id.endsWith(".hit")) return mob + " hurts";
                    }
                    id = id.substring(4);
                }
                return words(id);
        }
    }

    private static String mobName(String mob) {
        switch (mob) {
            case "enderdragon": return "Dragon";
            case "endermen": return "Enderman";
            case "guardian.elder": return "Elder Guardian";
            case "guardian.land": return "Guardian";
            case "horse.donkey": return "Donkey";
            case "horse.skeleton": return "Skeleton Horse";
            case "horse.zombie": return "Zombie Horse";
            case "irongolem": return "Iron Golem";
            default: return words(mob);
        }
    }

    private static String words(String id) {
        String text = id.replace('.', ' ').replace('_', ' ').replace('/', ' ').replace(':', ' ').trim();
        return text.isEmpty() ? null : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
