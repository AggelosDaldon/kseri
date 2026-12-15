package gr.daldon.kseri;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Read-only vanilla book, with localized pages shared by the crafting recipe. */
public final class GuideBook {
    private GuideBook(){}
    public static ItemStack create(){
        ItemStack book=new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag tag=book.getOrCreateTag();
        tag.putString("title","Xeri Guide");
        tag.putString("author","Xeri");
        tag.putBoolean("resolved",true);
        tag.putInt("generation",0);
        ListTag pages=new ListTag();
        for(int i=0;i<11;i++)pages.add(StringTag.valueOf(Component.Serializer.toJson(Component.translatable("book.kseri.guide."+i))));
        tag.put("pages",pages);
        return book;
    }
}
