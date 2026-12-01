package biocontainment;

import com.Harbinger.Spore.core.SblockEntities;
import com.example.turrets.client.registry.ModBlockEntities;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;

public interface DevicePower {
    IEnergyStorage biocontainmentEnergy();

    static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, SblockEntities.CDU.get(),
                (device, side) -> ((DevicePower) device).biocontainmentEnergy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.UV_SEARCHLIGHT.get(),
                (device, side) -> ((DevicePower) device).biocontainmentEnergy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.LASER_TURRET.get(),
                (device, side) -> ((DevicePower) device).biocontainmentEnergy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.MACHINE_GUN_TURRET.get(),
                (device, side) -> ((DevicePower) device).biocontainmentEnergy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.GRENADE_TURRET.get(),
                (device, side) -> ((DevicePower) device).biocontainmentEnergy());
    }

    final class Input extends EnergyStorage {
        private final BlockEntity owner;
        private long lastPaid = Long.MIN_VALUE;

        public Input(BlockEntity owner, int capacity) {
            super(capacity, capacity, 0);
            this.owner = owner;
        }

        @Override
        public boolean canReceive() {
            return !owner.isRemoved() && owner.getLevel() != null && !owner.getLevel().isClientSide;
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            if (amount <= 0) return 0;
            int received = super.receiveEnergy(amount, simulate);
            if (!simulate && received > 0) owner.setChanged();
            return received;
        }

        public boolean payForTick(long tick) {
            if (energy < capacity || lastPaid == tick) return false;
            energy = 0;
            lastPaid = tick;
            owner.setChanged();
            return true;
        }

        public boolean paidRecently(long tick) {
            return lastPaid == tick || lastPaid == tick - 1;
        }

        public void restore(int stored) {
            energy = Math.clamp(stored, 0, capacity);
            lastPaid = Long.MIN_VALUE;
        }
    }
}
