package fr.bball;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod("bball")
public class Basket {
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "bball");
    static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, "bball");
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, "bball");

    public static final RegistryObject<Item> BALLON =
            ITEMS.register("ballon", () -> new BallonItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Block> PANIER_ROUGE = panier("panier_rouge");
    public static final RegistryObject<Block> PANIER_BLEU = panier("panier_bleu");
    public static final RegistryObject<EntityType<BallonEntity>> BALLON_LANCE =
            ENTITIES.register("ballon_lance", () -> EntityType.Builder.<BallonEntity>of(BallonEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(8).updateInterval(2).build("ballon_lance"));

    static RegistryObject<Block> panier(String nom) {
        RegistryObject<Block> b = BLOCKS.register(nom,
                () -> new PanierBlock(BlockBehaviour.Properties.of().strength(2f).noOcclusion()));
        ITEMS.register(nom, () -> new BlockItem(b.get(), new Item.Properties()));
        return b;
    }

    public Basket() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(this::onglet);
        Reseau.enregistrer();
    }

    private void onglet(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            e.accept(BALLON);
            e.accept(PANIER_ROUGE);
            e.accept(PANIER_BLEU);
        }
    }
}
