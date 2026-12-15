package gr.daldon.kseri;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;

@Mod(Kseri.ID)
public final class Kseri {
    public static final String ID="kseri";
    public static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,ID);
    public static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,ID);
    public static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,ID);
    public static final java.util.Map<String,RegistryObject<net.minecraft.sounds.SoundEvent>> AUDIO=new java.util.HashMap<>();
    static {
        for(String name:new String[]{"card_place","shuffle","deal","capture","xeri"})
            AUDIO.put(name,SOUNDS.register(name,()->net.minecraft.sounds.SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(ID,name))));
    }
    public static final RegistryObject<TableBlock> TABLE=BLOCKS.register("table",()->new TableBlock(BlockBehaviour.Properties.copy(Blocks.SPRUCE_PLANKS).noOcclusion()));
    public static final RegistryObject<Item> TABLE_ITEM=ITEMS.register("table",()->new BlockItem(TABLE.get(),new Item.Properties()));
    public Kseri() {
        IEventBus bus=FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus); ITEMS.register(bus); SOUNDS.register(bus);
        bus.addListener(this::tab);
        Net.init();
        MinecraftForge.EVENT_BUS.register(Sessions.class);
    }
    private void tab(BuildCreativeModeTabContentsEvent e) {
        if(e.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS) { e.accept(TABLE_ITEM); e.accept(GuideBook.create()); }
    }
}
