package descent.exploration;

import descent.*;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.registries.*;

final class ExpeditionGear {
  private ExpeditionGear() {}

  static void register(DeferredRegister.Items items) {
    var ingot = items.registerSimpleItem("deepsteel_ingot", new Item.Properties().fireResistant());
    Tier steel =
        new SimpleTier(
            BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
            1820,
            9f,
            3.5f,
            14,
            () -> Ingredient.of(ingot.get()));
    items.register(
        "foreman_pick",
        () ->
            new PickaxeItem(
                steel,
                new Item.Properties()
                    .fireResistant()
                    .rarity(Rarity.RARE)
                    .attributes(DiggerItem.createAttributes(steel, 1, -2.8f))) {
              @Override
              public boolean mineBlock(
                  ItemStack stack,
                  Level level,
                  BlockState state,
                  BlockPos pos,
                  LivingEntity miner) {
                if (!level.isClientSide
                    && pos.getY() < -64
                    && state.getDestroySpeed(level, pos) > 0
                    && stack.isCorrectToolForDrops(state)) {
                  var effect = miner.getEffect(MobEffects.DIG_SPEED);
                  if (effect == null || effect.getDuration() < 30)
                    miner.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 100, 0));
                }
                return super.mineBlock(stack, level, state, pos, miner);
              }
            });
    items.register(
        "cinder_blade",
        () ->
            new SwordItem(
                steel,
                new Item.Properties()
                    .fireResistant()
                    .rarity(Rarity.EPIC)
                    .attributes(SwordItem.createAttributes(steel, 4, -2.4f))) {
              @Override
              public boolean hurtEnemy(
                  ItemStack stack, LivingEntity target, LivingEntity attacker) {
                boolean hit = super.hurtEnemy(stack, target, attacker);
                if (hit && !attacker.level().isClientSide) target.igniteForSeconds(4);
                return hit;
              }
            });
    var boots =
        items.register(
            "descent_boots",
            () ->
                new ArmorItem(
                    ArmorMaterials.DIAMOND,
                    ArmorItem.Type.BOOTS,
                    new Item.Properties().durability(475).fireResistant().rarity(Rarity.UNCOMMON)) {
                  @Override
                  public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
                    return repair.is(ingot.get());
                  }
                });
    NeoForge.EVENT_BUS.addListener(
        (LivingFallEvent e) -> {
          if (e.getEntity().getItemBySlot(EquipmentSlot.FEET).is(boots.get()))
            e.setDistance(Math.max(0, e.getDistance() - 8));
        });
  }
}
