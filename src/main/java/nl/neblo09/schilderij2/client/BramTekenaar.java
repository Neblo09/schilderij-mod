package nl.neblo09.schilderij2.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import nl.neblo09.schilderij2.Bram;
import nl.neblo09.schilderij2.SchilderijMod;

/** Bram: gewone spelersvorm met de skin-indeling die je kent. */
final class BramTekenaar extends MobRenderer<Bram, BramTekenaar.Staat, BramTekenaar.Model> {
    static final ModelLayerLocation LAAG = new ModelLayerLocation(Identifier.fromNamespaceAndPath(SchilderijMod.MODID, "bram"), "main");
    private static final Identifier SKIN = Identifier.fromNamespaceAndPath(SchilderijMod.MODID, "textures/entity/bram.png");

    static final class Staat extends LivingEntityRenderState { boolean vast; }

    BramTekenaar(EntityRendererProvider.Context c) { super(c, new Model(c.bakeLayer(LAAG)), 0.5F); }

    private static void deel(PartDefinition r, String n, int u, int v, float x, float y, int w, int h, int d, float px, float py) {
        r.addOrReplaceChild(n, CubeListBuilder.create().texOffs(u, v).addBox(x, y, -d / 2F, w, h, d), PartPose.offset(px, py, 0));
    }

    static LayerDefinition vorm() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        deel(r, "kop", 0, 0, -4, -8, 8, 8, 8, 0, 0);
        deel(r, "lijf", 16, 16, -4, 0, 8, 12, 4, 0, 0);
        deel(r, "arm_r", 40, 16, -3, -2, 4, 12, 4, -5, 2);
        deel(r, "arm_l", 32, 48, -1, -2, 4, 12, 4, 5, 2);
        deel(r, "been_r", 0, 16, -2, 0, 4, 12, 4, -1.9F, 12);
        deel(r, "been_l", 16, 48, -2, 0, 4, 12, 4, 1.9F, 12);
        return LayerDefinition.create(m, 64, 64);
    }

    @Override public Staat createRenderState() { return new Staat(); }
    @Override public Identifier getTextureLocation(Staat s) { return SKIN; }

    @Override
    public void extractRenderState(Bram b, Staat s, float deel) {
        super.extractRenderState(b, s, deel);
        s.vast = b.vast();
    }

    static final class Model extends EntityModel<Staat> {
        private final ModelPart kop, armR, armL, beenR, beenL;

        Model(ModelPart root) {
            super(root);
            kop = root.getChild("kop");
            armR = root.getChild("arm_r");
            armL = root.getChild("arm_l");
            beenR = root.getChild("been_r");
            beenL = root.getChild("been_l");
        }

        @Override
        public void setupAnim(Staat s) {
            super.setupAnim(s);
            if (s.vast) { // halverwege een roep om hulp geschilderd; beweegt helemaal niet
                kop.xRot = -0.12F;
                kop.yRot = 0.1F;
                armL.xRot = -1.35F;
                armL.yRot = -0.15F;
                armR.zRot = 0.35F;
                beenR.xRot = 0.3F;
                beenL.xRot = -0.3F;
                return;
            }
            float f = s.walkAnimationPos * 0.6662F, w = s.walkAnimationSpeed, t = s.ageInTicks;
            kop.xRot = s.xRot * Mth.DEG_TO_RAD;
            kop.yRot = s.yRot * Mth.DEG_TO_RAD;
            beenR.xRot = Mth.cos(f) * 1.4F * w;
            beenL.xRot = -Mth.cos(f) * 1.4F * w;
            armR.xRot = -Mth.cos(f) * w;
            armL.xRot = Mth.cos(f) * w;
            armR.zRot = 0.05F + 0.03F * Mth.cos(t * 0.09F);
            armL.zRot = -0.05F - 0.03F * Mth.cos(t * 0.09F);
        }
    }
}
