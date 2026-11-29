package com.dmzbettervisualforms.mixin;

import com.dragonminez.client.render.layer.DMZPlayerArmorLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * O peitoral (osso {@code armorBody}) e a calca (osso {@code armorLeggingsBody}) tem o mesmo tamanho e a mesma folga do DMZ,
 * entao as duas caixas se sobrepoem e a calca "come" a borda do peitoral (armadura do Vegeta cortada). Aqui o peitoral
 * ganha mais 0,1 px de folga em cada lado, so no osso do corpo.
 */
@Mixin(value = DMZPlayerArmorLayer.class, remap = false)
public abstract class ChestOverPantsMixin {

    private static final float EXTRA_PX = 0.1f;

    @Shadow
    protected abstract ModelPart.Cube getReferenceCubeForModel(GeoBone bone, ModelPart part);

    @Inject(method = "prepModelPartForRender", at = @At("TAIL"), require = 0)
    private void bvf$chestOverPants(PoseStack poseStack, GeoBone bone, ModelPart part, CallbackInfo ci) {
        if (!"armorBody".equals(bone.getName()) || bone.getCubes().isEmpty()) return;
        ModelPart.Cube ref = getReferenceCubeForModel(bone, part);
        if (ref == null) return;
        var size = bone.getCubes().get(0).size();
        float kx = grow(size.x());
        float ky = grow(size.y());
        float kz = grow(size.z());
        Vector3f centre = new Vector3f((ref.minX + ref.maxX) * 0.5f, (ref.minY + ref.maxY) * 0.5f, (ref.minZ + ref.maxZ) * 0.5f);
        if (part.xRot != 0f || part.yRot != 0f || part.zRot != 0f) {
            centre.rotate(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot));
        }
        centre.add(part.x, part.y, part.z).div(16f);
        poseStack.translate(centre.x, centre.y, centre.z);
        poseStack.scale(kx, ky, kz);
        poseStack.translate(-centre.x, -centre.y, -centre.z);
    }

    private static float grow(double sizePx) {
        return sizePx <= 0.0 ? 1f : (float) ((sizePx + 2.0 * EXTRA_PX) / sizePx);
    }
}
