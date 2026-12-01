package biocontainment.mixin;

import com.Harbinger.Spore.SBlockEntities.CDUBlockEntity;
import com.Harbinger.Spore.Sblocks.CDUBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CDUBlockEntity.class, remap = false)
public abstract class CduPowerMixin extends BlockEntity implements biocontainment.DevicePower {
    @Unique private static final int biocontainment$cost = 14_000;
    @Unique private static final String biocontainment$energyKey = "biocontainment:cdu_energy";

    protected CduPowerMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public IEnergyStorage biocontainmentEnergy() {
        return biocontainment$input;
    }

    @Unique
    private final biocontainment.DevicePower.Input biocontainment$input =
            new biocontainment.DevicePower.Input(this, biocontainment$cost);

    @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
    private static void biocontainment$charge(Level level, BlockPos pos, BlockState state,
            CDUBlockEntity cdu, CallbackInfo callback) {
        var power = (CduPowerMixin) (Object) cdu;
        long tick = level.getGameTime();
        if (level.isClientSide || cdu.getFuel() <= 0 || !CDUBlock.isCDUUsable(pos, level)
                || !power.biocontainment$input.payForTick(tick)) {
            callback.cancel();
        }
    }

    @Inject(method = "isRunning", at = @At("RETURN"), cancellable = true)
    private void biocontainment$requirePaidWork(CallbackInfoReturnable<Boolean> callback) {
        if (level == null || level.isClientSide) return;
        long tick = level.getGameTime();
        if (!biocontainment$input.paidRecently(tick)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void biocontainment$saveEnergy(CompoundTag tag, HolderLookup.Provider provider, CallbackInfo callback) {
        tag.putInt(biocontainment$energyKey, biocontainment$input.getEnergyStored());
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void biocontainment$loadEnergy(CompoundTag tag, HolderLookup.Provider provider, CallbackInfo callback) {
        biocontainment$input.restore(tag.getInt(biocontainment$energyKey));
    }
}
