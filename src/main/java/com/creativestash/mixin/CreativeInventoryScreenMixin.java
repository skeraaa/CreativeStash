package com.creativestash.mixin;

import com.creativestash.CreativeStashClient;
import com.creativestash.StashStorage;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeInventoryScreen.class)
public abstract class CreativeInventoryScreenMixin extends HandledScreen<CreativeInventoryScreen.CreativeScreenHandler> {

    @Shadow private static ItemGroup selectedTab;
    @Shadow private float scrollPosition;

    public CreativeInventoryScreenMixin(CreativeInventoryScreen.CreativeScreenHandler screenHandler, PlayerInventory playerInventory, Text text) {
        super(screenHandler, playerInventory, text);
    }

    @Unique
    private boolean isStashTab() {
        return selectedTab == CreativeStashClient.STASH_TAB;
    }

    @Unique
    private int getRowOffset() {
        int totalRows = Math.max(5, StashStorage.ITEMS.size() / 9);
        int scrollableRows = Math.max(0, totalRows - 5);
        return Math.round(this.scrollPosition * scrollableRows);
    }

    @Unique
    private void syncSlotsToScreen() {
        if (!isStashTab()) return;
        StashStorage.ensureCapacity();
        int rowOffset = getRowOffset();
        this.handler.itemList.clear();

        for (int i = 0; i < 45; i++) {
            int storageIndex = (rowOffset * 9) + i;
            ItemStack stack = storageIndex < StashStorage.ITEMS.size()
                    ? StashStorage.ITEMS.get(storageIndex)
                    : ItemStack.EMPTY;
            this.handler.itemList.add(stack.copy());
        }
        this.handler.scrollItems(this.scrollPosition);
    }

    @Unique
    private void saveCurrentState() {
        if (this.client != null && this.client.world != null) {
            StashStorage.ensureCapacity();
            StashStorage.save(this.client.world.getRegistryManager());
        }
    }

    @Inject(method = "setSelectedTab", at = @At("TAIL"))
    private void onSetSelectedTab(ItemGroup group, CallbackInfo ci) {
        if (group == CreativeStashClient.STASH_TAB) {
            this.scrollPosition = 0.0F;
            syncSlotsToScreen();
        }
    }

    @Inject(method = "onMouseClick", at = @At("HEAD"), cancellable = true)
    private void onStashMouseClick(Slot slot, int slotId, int button, SlotActionType actionType, CallbackInfo ci) {
        if (!isStashTab() || slot == null) return;

        if (slot.inventory != this.client.player.getInventory() && slot.getIndex() >= 0 && slot.getIndex() < 45) {
            ci.cancel();

            int storageIndex = (getRowOffset() * 9) + slot.getIndex();
            while (StashStorage.ITEMS.size() <= storageIndex) {
                StashStorage.ITEMS.add(ItemStack.EMPTY);
            }

            ItemStack stored = StashStorage.ITEMS.get(storageIndex);
            ItemStack cursor = this.handler.getCursorStack();

            if (actionType == SlotActionType.CLONE && cursor.isEmpty() && !stored.isEmpty()) {
                ItemStack copy = stored.copy();
                copy.setCount(copy.getMaxCount());
                this.handler.setCursorStack(copy);
            } else if (actionType == SlotActionType.QUICK_MOVE) {
                if (!stored.isEmpty()) {
                    if (this.client.player.getInventory().insertStack(stored.copy())) {
                        StashStorage.ITEMS.set(storageIndex, ItemStack.EMPTY);
                        this.client.player.playerScreenHandler.sendContentUpdates();
                    }
                }
            } else if (actionType == SlotActionType.PICKUP) {
                if (cursor.isEmpty()) {
                    if (!stored.isEmpty()) {
                        if (button == 1 && stored.getCount() > 1) {
                            int half = (stored.getCount() + 1) / 2;
                            this.handler.setCursorStack(stored.split(half));
                        } else {
                            this.handler.setCursorStack(stored);
                            StashStorage.ITEMS.set(storageIndex, ItemStack.EMPTY);
                        }
                    }
                } else {
                    if (stored.isEmpty()) {
                        if (button == 1) {
                            StashStorage.ITEMS.set(storageIndex, cursor.split(1));
                        } else {
                            StashStorage.ITEMS.set(storageIndex, cursor);
                            this.handler.setCursorStack(ItemStack.EMPTY);
                        }
                    } else if (ItemStack.areItemsAndComponentsEqual(stored, cursor)) {
                        int max = stored.getMaxCount();
                        int space = max - stored.getCount();
                        if (space > 0) {
                            int toAdd = (button == 1) ? 1 : Math.min(space, cursor.getCount());
                            stored.increment(toAdd);
                            cursor.decrement(toAdd);
                        }
                    } else {
                        StashStorage.ITEMS.set(storageIndex, cursor);
                        this.handler.setCursorStack(stored);
                    }
                }
            }

            syncSlotsToScreen();
            saveCurrentState();
        }
        else if (slot.inventory == this.client.player.getInventory() && actionType == SlotActionType.QUICK_MOVE && slot.hasStack()) {
            ci.cancel();
            ItemStack playerStack = slot.getStack();
            StashStorage.ensureCapacity();

            for (int i = 0; i < StashStorage.ITEMS.size(); i++) {
                ItemStack existing = StashStorage.ITEMS.get(i);
                if (!existing.isEmpty() && ItemStack.areItemsAndComponentsEqual(existing, playerStack) && existing.getCount() < existing.getMaxCount()) {
                    int space = existing.getMaxCount() - existing.getCount();
                    int move = Math.min(space, playerStack.getCount());
                    existing.increment(move);
                    playerStack.decrement(move);
                    if (playerStack.isEmpty()) break;
                }
            }
            if (!playerStack.isEmpty()) {
                for (int i = 0; i < StashStorage.ITEMS.size(); i++) {
                    if (StashStorage.ITEMS.get(i).isEmpty()) {
                        StashStorage.ITEMS.set(i, playerStack.copy());
                        playerStack.setCount(0);
                        break;
                    }
                }
            }

            slot.setStack(playerStack.isEmpty() ? ItemStack.EMPTY : playerStack);
            this.client.player.playerScreenHandler.sendContentUpdates();
            syncSlotsToScreen();
            saveCurrentState();
        }
    }
}
