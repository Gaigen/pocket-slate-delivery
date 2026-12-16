package com.gaigen.slatedelivery.mixin;

import com.gaigen.slatedelivery.CoinInventory;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class CoinInventoryMixin implements CoinInventory.Receipt {
    @Unique private UUID slateDelivery$receipt;

    @Override public UUID slateDelivery$coinMove() { return slateDelivery$receipt; }
    @Override public void slateDelivery$setCoinMove(UUID value) { slateDelivery$receipt = value; }

    @Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
    private void slateDelivery$writeCoinMove(CompoundTag tag, CallbackInfo callback) {
        if (slateDelivery$receipt != null) tag.putUUID(CoinInventory.RECEIPT_TAG, slateDelivery$receipt);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
    private void slateDelivery$readCoinMove(CompoundTag tag, CallbackInfo callback) {
        slateDelivery$receipt = tag.hasUUID(CoinInventory.RECEIPT_TAG) ? tag.getUUID(CoinInventory.RECEIPT_TAG) : null;
    }

    @Inject(method = "restoreFrom", at = @At("RETURN"))
    private void slateDelivery$keepCoinMoveOnRespawn(ServerPlayer previous, boolean keepEverything, CallbackInfo callback) {
        slateDelivery$receipt = ((CoinInventory.Receipt) previous).slateDelivery$coinMove();
    }
}
