package fr.lapapeterie.temps.mixin;

import fr.lapapeterie.temps.client.NeigeHiver;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Neige d'hiver, affichage seulement : la pluie est dessinée en flocons sur le fil de rendu du client.
 * Le serveur (même intégré, en solo) garde la pluie : pas de couche de neige, pas de glace, chaudrons inchangés.
 */
@Mixin(Biome.class)
public abstract class BiomeMixin {
    @Inject(method = "getPrecipitationAt", at = @At("RETURN"), cancellable = true)
    private void lapapeterie_temps$neigeHiver(BlockPos pos, CallbackInfoReturnable<Biome.Precipitation> cir) {
        if (cir.getReturnValue() == Biome.Precipitation.RAIN && NeigeHiver.active((Biome) (Object) this)) {
            cir.setReturnValue(Biome.Precipitation.SNOW);
        }
    }
}
