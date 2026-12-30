package nl.neblo09.schilderij2.client;

import com.mojang.blaze3d.vertex.PoseStack;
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
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.EntityRenderersEvent;
import nl.neblo09.schilderij2.Geschilderde;
import nl.neblo09.schilderij2.SchilderijMod;

public final class ClientDingen {
    private static final ModelLayerLocation LAAG = new ModelLayerLocation(Identifier.fromNamespaceAndPath(SchilderijMod.MODID, "geschilderde"), "main");

    public static void init() {
        EntityRenderersEvent.RegisterLayerDefinitions.BUS.addListener(e -> {
            e.registerLayerDefinition(LAAG, ClientDingen::vorm);
            e.registerLayerDefinition(BramTekenaar.LAAG, BramTekenaar::vorm);
        });
        EntityRenderersEvent.RegisterRenderers.BUS.addListener(e -> {
            e.registerEntityRenderer(SchilderijMod.GESCHILDERDE.get(), Tekenaar::new);
            e.registerEntityRenderer(SchilderijMod.BRAM.get(), BramTekenaar::new);
        });
    }

    private static CubeListBuilder plat(int u, int v, float x, float y, int w, int h) {
        return CubeListBuilder.create().texOffs(u, v).addBox(x, y, 0, w, h, 0);
    }

    /** Alles heeft diepte 0: van opzij zie je hem bijna niet. Totaal 58 pixels lang; voeten op y = 24. */
    private static LayerDefinition vorm() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("lijf", plat(32, 0, -7, 0, 14, 20), PartPose.offset(0, -20, 0));
        root.addOrReplaceChild("kop", plat(0, 0, -7, -17, 14, 18), PartPose.offset(0, -19, -0.3F));
        root.addOrReplaceChild("gil", plat(0, 40, -7, -17, 14, 18), PartPose.offset(0, -19, -0.3F));
        // alleen te zien als hij met zijn rug naar je toe zit
        root.addOrReplaceChild("rug", plat(32, 40, -7, 0, 14, 20), PartPose.offset(0, -20, 0));
        root.addOrReplaceChild("achterkop", plat(0, 64, -7, -17, 14, 18), PartPose.offset(0, -19, 0.3F));
        root.addOrReplaceChild("arm_r", plat(64, 0, -3, 0, 6, 28), PartPose.offset(-6, -17, -0.2F));
        root.addOrReplaceChild("arm_l", plat(80, 0, -3, 0, 6, 28), PartPose.offset(6, -17, -0.2F));
        root.addOrReplaceChild("been_r", plat(64, 40, -3, 0, 6, 24), PartPose.offset(-3.5F, 0, 0.1F));
        root.addOrReplaceChild("been_l", plat(80, 40, -3, 0, 6, 24), PartPose.offset(3.5F, 0, 0.1F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    static final class Staat extends LivingEntityRenderState {
        int houding;
    }

    static final class Model extends EntityModel<Staat> {
        private final ModelPart kop, gil, armR, armL, beenR, beenL, lijf, rug, achterkop;

        Model(ModelPart root) {
            super(root);
            kop = root.getChild("kop");
            gil = root.getChild("gil");
            armR = root.getChild("arm_r");
            armL = root.getChild("arm_l");
            beenR = root.getChild("been_r");
            beenL = root.getChild("been_l");
            lijf = root.getChild("lijf");
            rug = root.getChild("rug");
            achterkop = root.getChild("achterkop");
        }

        @Override
        public void setupAnim(Staat s) {
            super.setupAnim(s);
            float t = s.ageInTicks;
            // hij beweegt schokkerig, als losse tekeningen achter elkaar
            float stap = (float) Math.floor(t / 3) * 3;
            boolean huilt = s.houding == Geschilderde.HUILT;
            rug.visible = achterkop.visible = huilt;
            lijf.visible = !huilt;
            if (huilt) {
                huil(t, stap);
                return;
            }
            boolean open = s.houding >= Geschilderde.GRIJPT;
            kop.visible = !open;
            gil.visible = open;
            ModelPart hoofd = open ? gil : kop;
            hoofd.zRot = 0.12F * Mth.sin(stap * 0.37F) + (s.houding == Geschilderde.STIL ? 0.16F : 0);
            if (s.houding == Geschilderde.RENT) {
                float f = stap * 0.75F;
                beenR.zRot = 0.75F * Mth.sin(f);
                beenL.zRot = -0.75F * Mth.sin(f);
                armR.zRot = 0.5F - 0.9F * Mth.sin(f);
                armL.zRot = -0.5F + 0.9F * Mth.sin(f);
                lijf.zRot = 0.06F * Mth.sin(f * 2);
            } else if (open) {
                float r = 0.12F * Mth.sin(stap * 1.3F);
                armR.zRot = 2.3F + r;
                armL.zRot = -2.3F + r;
                hoofd.xScale = 1.12F;
                hoofd.yScale = 1.2F + 0.06F * Mth.sin(stap * 2.1F);
            } else {
                armR.zRot = 0.10F + 0.03F * Mth.sin(stap * 0.2F);
                armL.zRot = -0.10F - 0.03F * Mth.sin(stap * 0.23F);
                beenR.zRot = 0.03F;
                beenL.zRot = -0.03F;
            }
        }

        /** op de grond, benen opzij, handen voor zijn gezicht, schokkende schouders */
        private void huil(float t, float stap) {
            kop.visible = gil.visible = false;
            float schok = Math.max(0, Mth.sin(t * 0.55F)) * Math.max(0, Mth.sin(t * 0.09F)) * 1.6F;
            root().y += 21 - schok;
            beenR.zRot = 1.42F;
            beenL.zRot = -1.42F;
            achterkop.y += 5 + schok;
            achterkop.zRot = 0.10F * Mth.sin(stap * 0.12F);
            armR.zRot = -2.55F;
            armL.zRot = 2.55F;
            armR.yScale = armL.yScale = 0.55F;
        }
    }

    static final class Tekenaar extends MobRenderer<Geschilderde, Staat, Model> {
        private static final Identifier SKIN = Identifier.fromNamespaceAndPath(SchilderijMod.MODID, "textures/entity/geschilderde.png");
        private static final RenderType OGEN = RenderTypes.eyes(Identifier.fromNamespaceAndPath(SchilderijMod.MODID, "textures/entity/geschilderde_ogen.png"));

        Tekenaar(EntityRendererProvider.Context c) {
            super(c, new Model(c.bakeLayer(LAAG)), 0.0F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() { return OGEN; }
            });
        }

        @Override public Staat createRenderState() { return new Staat(); }
        @Override public Identifier getTextureLocation(Staat s) { return SKIN; }

        @Override
        public void extractRenderState(Geschilderde e, Staat s, float deel) {
            super.extractRenderState(e, s, deel);
            s.houding = e.houding();
            if (s.houding == Geschilderde.HUILT) s.bodyRot = e.getYRot();
        }

        @Override
        protected void scale(Staat s, PoseStack pose) { pose.scale(0.75F, 0.75F, 0.75F); }
    }
}
