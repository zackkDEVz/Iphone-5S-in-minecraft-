package com.example.iphone5s;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class IPhoneMod implements ModInitializer {
    public static final String MOD_ID = "iphone5s";
    /** O lado cliente troca isto para abrir a tela do celular. */
    public static Runnable openPhone = () -> {};
    public static final Item IPHONE = new IPhoneItem(new Item.Settings().maxCount(1));

    @Override
    public void onInitialize() {
        Registry.register(Registries.ITEM, new Identifier(MOD_ID, "iphone5s"), IPHONE);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(e -> e.add(IPHONE));
    }
}
