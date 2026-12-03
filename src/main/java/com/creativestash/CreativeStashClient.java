package com.creativestash;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class CreativeStashClient implements ClientModInitializer {
    public static final String MOD_ID = "creativestash";
    public static final RegistryKey<ItemGroup> STASH_TAB_KEY = RegistryKey.of(
            RegistryKeys.ITEM_GROUP,
            Identifier.of(MOD_ID, "stash")
    );
    public static ItemGroup STASH_TAB;

    @Override
    public void onInitializeClient() {
        STASH_TAB = Registry.register(
                Registries.ITEM_GROUP,
                STASH_TAB_KEY,
                FabricItemGroup.builder()
                        .icon(() -> new ItemStack(Items.ENDER_CHEST))
                        .displayName(Text.literal("Creative Stash"))
                        .entries((displayContext, entries) -> {
                            // Добавляем пустышку, чтобы Fabric не прятал пустую вкладку
                            entries.add(Items.PAPER);
                        })
                        .build()
        );

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            StashStorage.load(handler.getRegistryManager());
        });
    }
}
