package biocontainment.mixin;

import biocontainment.Homeworld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PlacedFeature.class, remap = false)
abstract class PlacedFeatureMixin {
    @Unique private static final ResourceKey<ConfiguredFeature<?, ?>> BIOCONTAINMENT_FOLIAGE =
        ResourceKey.create(Registries.CONFIGURED_FEATURE, ResourceLocation.parse("spore:ground_fungal_foliage"));
    @Shadow public abstract Holder<ConfiguredFeature<?, ?>> feature();

    @Inject(method = "placeWithContext", at = @At("HEAD"), cancellable = true)
    private void biocontainment$checkFoliage(PlacementContext context, RandomSource random, BlockPos pos,
                                            CallbackInfoReturnable<Boolean> result) {
        if (feature().is(BIOCONTAINMENT_FOLIAGE) && !Homeworld.KEY.equals(context.getLevel().getLevel().dimension())) {
            result.setReturnValue(false);
        }
    }
}
