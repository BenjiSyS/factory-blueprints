package benjisys.blueprints.mixin;

import benjisys.blueprints.EasyPlace;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class UseItem {
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void blueprints$easyPlace(CallbackInfo info) {
        if (EasyPlace.stops((Minecraft) (Object) this)) info.cancel();
    }
}
