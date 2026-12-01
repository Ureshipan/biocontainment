package biocontainment.mixin;

import biocontainment.DevicePower;
import com.example.turrets.blockentity.GrenadeTurretBlockEntity;
import com.example.turrets.blockentity.LaserTurretBlockEntity;
import com.example.turrets.blockentity.MachineGunTurretBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = {LaserTurretBlockEntity.class, MachineGunTurretBlockEntity.class,
        GrenadeTurretBlockEntity.class}, remap = false)
public abstract class TurretPowerMixin extends BlockEntity implements DevicePower {
    @Unique private static final String biocontainment$energyKey = "biocontainment:turret_energy";
    @Unique private final Input biocontainment$input = new Input(this, 1_120);

    protected TurretPowerMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public IEnergyStorage biocontainmentEnergy() {
        return biocontainment$input;
    }

    // All three tick methods store one selected target before their firing branch.
    @ModifyVariable(method = "tick", at = @At("STORE"), ordinal = 0, allow = 1)
    private static LivingEntity biocontainment$requirePaidTarget(LivingEntity target, Level level, BlockPos pos) {
        if (target == null) return null;
        var turret = (TurretPowerMixin) (Object) level.getBlockEntity(pos);
        return turret != null && turret.biocontainment$input.payForTick(level.getGameTime()) ? target : null;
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
