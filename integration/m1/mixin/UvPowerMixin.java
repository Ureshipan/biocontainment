package biocontainment.mixin;

import biocontainment.DevicePower;
import com.example.turrets.compat.spore.UVSearchlightBlockEntity;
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

@Mixin(value = UVSearchlightBlockEntity.class, remap = false)
public abstract class UvPowerMixin extends BlockEntity implements DevicePower {
    @Unique private static final String biocontainment$energyKey = "biocontainment:uv_energy";
    @Unique private final Input biocontainment$input = new Input(this, 5_600);

    protected UvPowerMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public IEnergyStorage biocontainmentEnergy() {
        return biocontainment$input;
    }

    @Inject(method = "serverTick", at = @At(value = "INVOKE", target =
            "Lcom/example/turrets/compat/spore/UVSearchlightBlockEntity;scanNextGroup(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"),
            cancellable = true)
    private static void biocontainment$charge(Level level, BlockPos pos, BlockState state,
            UVSearchlightBlockEntity light, CallbackInfo callback) {
        var power = (UvPowerMixin) (Object) light;
        if (!power.biocontainment$input.payForTick(level.getGameTime())) callback.cancel();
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
