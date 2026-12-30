package nl.neblo09.schilderij2;

import java.util.function.Consumer;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import nl.neblo09.schilderij2.client.ClientDingen;

@Mod(SchilderijMod.MODID)
public final class SchilderijMod {
    public static final String MODID = "schilderij2";

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);

    public static final RegistryObject<SoundEvent> GEKRAS = geluid("gekras"), BONS = geluid("bons"), RENNEN = geluid("rennen"),
            ADEM = geluid("adem"), GIL = geluid("gil"), VIOOL = geluid("viool"), SCHEUR = geluid("scheur"), FLUISTER = geluid("fluister"),
            SLOK = geluid("slok"), UITGANG = geluid("uitgang"), WERELD = geluid("wereld"),
            HUILEN = geluid("huilen"), VREDE = geluid("vrede"), DOOSJE = geluid("doosje"), VRIJ = geluid("vrij");

    public static final RegistryObject<EntityType<Geschilderde>> GESCHILDERDE = ENTITIES.register("geschilderde",
            () -> EntityType.Builder.of(Geschilderde::new, MobCategory.MISC).sized(0.6F, 2.7F).eyeHeight(2.35F)
                    .clientTrackingRange(10).updateInterval(1).fireImmune().noSave().build(ENTITIES.key("geschilderde")));

    public static final RegistryObject<EntityType<Bram>> BRAM = ENTITIES.register("bram",
            () -> EntityType.Builder.of(Bram::new, MobCategory.MISC).sized(0.6F, 1.8F).eyeHeight(1.62F)
                    .clientTrackingRange(10).fireImmune().build(ENTITIES.key("bram")));

    static Identifier id(String naam) { return Identifier.fromNamespaceAndPath(MODID, naam); }

    private static RegistryObject<SoundEvent> geluid(String naam) {
        return SOUNDS.register(naam, () -> SoundEvent.createVariableRangeEvent(id(naam)));
    }

    public SchilderijMod(FMLJavaModLoadingContext context) {
        var bus = context.getModBusGroup();
        SOUNDS.register(bus);
        ENTITIES.register(bus);
        EntityAttributeCreationEvent.BUS.addListener(e -> {
            e.put(GESCHILDERDE.get(), Geschilderde.attributes().build());
            e.put(BRAM.get(), Bram.attributes().build());
        });
        if (FMLEnvironment.dist == Dist.CLIENT) ClientDingen.init();

        TickEvent.ServerTickEvent.Post.BUS.addListener(e -> Verhaal.tick(e.server()));
        Consumer<ServerStartedEvent> start = e -> Verhaal.start(e.getServer());
        ServerStartedEvent.BUS.addListener(start);
        Consumer<ServerStoppingEvent> stop = e -> Verhaal.opslaan(e.getServer());
        ServerStoppingEvent.BUS.addListener(stop);
        Consumer<RegisterCommandsEvent> commandos = Commandos::register;
        RegisterCommandsEvent.BUS.addListener(commandos);
        if (Proef.AAN) Proef.init();
    }
}
