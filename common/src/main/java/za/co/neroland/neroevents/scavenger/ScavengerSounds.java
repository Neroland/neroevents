package za.co.neroland.neroevents.scavenger;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import za.co.neroland.neroevents.NeroEventsCommon;

/** The scavenger's voice and tools: {@code sounds.json} entries, sent as direct events like the payload sounds. */
final class ScavengerSounds {

    static final SoundEvent AMBIENT = of("ambient");
    static final SoundEvent HURT = of("hurt");
    static final SoundEvent DEATH = of("death");
    static final SoundEvent WORK = of("work");
    static final SoundEvent TORCH = of("torch");

    private ScavengerSounds() {
    }

    private static SoundEvent of(String name) {
        return SoundEvent.createVariableRangeEvent(
                Identifier.fromNamespaceAndPath(NeroEventsCommon.MOD_ID, "entity.scavenger." + name));
    }
}
