package fr.lapapeterie.temps.mixin;

import fr.lapapeterie.temps.TempsServeur;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fabric n'a pas d'événement « commande » : /time set est intercepté ici (Forge : CommandEvent). */
@Mixin(Commands.class)
public abstract class CommandsMixin {
    @Inject(method = "performPrefixedCommand", at = @At("HEAD"), cancellable = true)
    private void lapapeterie_temps$timeSet(CommandSourceStack src, String cmd, CallbackInfoReturnable<Integer> cir) {
        if (TempsServeur.timeSet(cmd, src)) cir.setReturnValue(1);
    }
}
