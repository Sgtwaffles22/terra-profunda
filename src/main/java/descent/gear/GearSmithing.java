package descent.gear;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Normal smithing slots and component transfer, with proportional wear for tier changes. */
public final class GearSmithing extends SmithingTransformRecipe {
  private final Ingredient pattern, gear, cost;
  private final ItemStack output;

  public GearSmithing(Ingredient pattern, Ingredient gear, Ingredient cost, ItemStack output) {
    super(pattern, gear, cost, output);
    this.pattern = pattern;
    this.gear = gear;
    this.cost = cost;
    this.output = output;
  }

  @Override
  public ItemStack assemble(SmithingRecipeInput input, HolderLookup.Provider access) {
    var before = input.base();
    var after = super.assemble(input, access);
    if (before.getMaxDamage() > 0 && after.getMaxDamage() > 0) {
      long numerator = (long) before.getDamageValue() * after.getMaxDamage();
      int wear = (int) Math.ceilDiv(numerator, before.getMaxDamage());
      after.setDamageValue(Math.clamp(wear, 0, after.getMaxDamage() - 1));
    }
    if (after.isEnchanted())
      EnchantmentHelper.updateEnchantments(
          after, e -> e.removeIf(h -> !after.supportsEnchantment(h)));
    return after;
  }

  @Override
  public RecipeSerializer<?> getSerializer() {
    return Equipment.SMITH.get();
  }

  public static final class Serializer implements RecipeSerializer<GearSmithing> {
    private static final MapCodec<GearSmithing> CODEC =
        RecordCodecBuilder.mapCodec(
            i ->
                i.group(
                        Ingredient.CODEC_NONEMPTY.fieldOf("template").forGetter(r -> r.pattern),
                        Ingredient.CODEC_NONEMPTY.fieldOf("base").forGetter(r -> r.gear),
                        Ingredient.CODEC_NONEMPTY.fieldOf("addition").forGetter(r -> r.cost),
                        ItemStack.SINGLE_ITEM_CODEC.fieldOf("result").forGetter(r -> r.output))
                    .apply(i, GearSmithing::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, GearSmithing> STREAM =
        StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC,
            r -> r.pattern,
            Ingredient.CONTENTS_STREAM_CODEC,
            r -> r.gear,
            Ingredient.CONTENTS_STREAM_CODEC,
            r -> r.cost,
            ItemStack.STREAM_CODEC,
            r -> r.output,
            GearSmithing::new);

    public MapCodec<GearSmithing> codec() {
      return CODEC;
    }

    public StreamCodec<RegistryFriendlyByteBuf, GearSmithing> streamCodec() {
      return STREAM;
    }
  }
}
