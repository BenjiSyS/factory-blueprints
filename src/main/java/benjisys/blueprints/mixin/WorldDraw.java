package benjisys.blueprints.mixin;

//? if =1.21.9 {
/*import benjisys.blueprints.Ghosts;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class WorldDraw {
    @Inject(method = "submitEntities", at = @At("TAIL"))
    private void blueprints$draw(PoseStack stack, LevelRenderState state, SubmitNodeCollector out, CallbackInfo info) {
        Ghosts.submit.draw(stack, state.cameraRenderState.pos, out);
    }
}
*///?}
