package biocontainment;

import com.Harbinger.Spore.core.SblockEntities;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;

public interface CduPower {
    IEnergyStorage biocontainmentEnergy();

    static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, SblockEntities.CDU.get(),
                (cdu, side) -> ((CduPower) cdu).biocontainmentEnergy());
    }

    final class Input extends EnergyStorage {
        private final BlockEntity owner;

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

        public boolean hasCharge() {
            return energy == capacity;
        }

        public void spendCharge() {
            energy = 0;
            owner.setChanged();
        }

        public void restore(int stored) {
            energy = Math.clamp(stored, 0, capacity);
        }
    }
}
