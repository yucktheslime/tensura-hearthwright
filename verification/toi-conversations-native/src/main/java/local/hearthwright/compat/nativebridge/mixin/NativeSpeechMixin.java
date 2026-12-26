package local.hearthwright.compat.nativebridge.mixin;
import local.hearthwright.compat.nativebridge.NativeAudio;
import java.util.UUID;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.resources.sounds.SoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(targets="net.conczin.mca.client.tts.SpeechManager",remap=false)
public abstract class NativeSpeechMixin {
    @Redirect(method="tryPlayVoicePackSound",at=@At(value="INVOKE",target="Lnet/minecraft/client/sounds/SoundManager;play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V"))
    private void hwtoi$capture(SoundManager manager,SoundInstance sound,String phrase,UUID speaker,VillagerEntityMCA villager){
        NativeAudio.nativeSound(sound,speaker);manager.play(sound);
    }
}
