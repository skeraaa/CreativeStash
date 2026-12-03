package com.creativestash;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryOps;
import net.minecraft.registry.RegistryWrapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class StashStorage {
    private static final Path FILE_PATH = FabricLoader.getInstance().getConfigDir().resolve("creative_stash.nbt");
    public static final List<ItemStack> ITEMS = new ArrayList<>();

    public static void ensureCapacity() {
        while (ITEMS.size() < 45) {
            ITEMS.add(ItemStack.EMPTY);
        }
        while (ITEMS.size() % 9 != 0) {
            ITEMS.add(ItemStack.EMPTY);
        }
        boolean lastRowHasItems = false;
        for (int i = ITEMS.size() - 9; i < ITEMS.size(); i++) {
            if (!ITEMS.get(i).isEmpty()) {
                lastRowHasItems = true;
                break;
            }
        }
        if (lastRowHasItems) {
            for (int i = 0; i < 9; i++) {
                ITEMS.add(ItemStack.EMPTY);
            }
        }
    }

    public static void save(RegistryWrapper.WrapperLookup registries) {
        if (registries == null) return;
        try {
            NbtCompound root = new NbtCompound();
            NbtList list = new NbtList();
            RegistryOps<NbtElement> ops = registries.getOps(NbtOps.INSTANCE);

            for (int i = 0; i < ITEMS.size(); i++) {
                ItemStack stack = ITEMS.get(i);
                if (!stack.isEmpty()) {
                    NbtCompound entry = new NbtCompound();
                    entry.putInt("Slot", i);
                    ItemStack.CODEC.encodeStart(ops, stack)
                            .result()
                            .ifPresent(tag -> entry.put("Item", tag));
                    list.add(entry);
                }
            }
            root.put("Items", list);
            NbtIo.write(root, FILE_PATH);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void load(RegistryWrapper.WrapperLookup registries) {
        ITEMS.clear();
        ensureCapacity();
        if (registries == null || !Files.exists(FILE_PATH)) return;

        try {
            NbtCompound root = NbtIo.read(FILE_PATH);
            if (root != null && root.contains("Items")) {
                NbtList list = root.getListOrEmpty("Items");
                RegistryOps<NbtElement> ops = registries.getOps(NbtOps.INSTANCE);

                for (int i = 0; i < list.size(); i++) {
                    NbtCompound entry = list.getCompoundOrEmpty(i);
                    int slot = entry.getInt("Slot", -1);
                    if (slot >= 0 && entry.contains("Item")) {
                        while (ITEMS.size() <= slot) {
                            ITEMS.add(ItemStack.EMPTY);
                        }
                        ItemStack.CODEC.parse(ops, entry.get("Item"))
                                .result()
                                .ifPresent(stack -> ITEMS.set(slot, stack));
                    }
                }
            }
            ensureCapacity();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
