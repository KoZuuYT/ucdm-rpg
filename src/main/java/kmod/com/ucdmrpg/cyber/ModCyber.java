package kmod.com.ucdmrpg.cyber;

import kmod.com.ucdmrpg.UcdmRpg;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;

import java.util.EnumMap;
import java.util.Map;

/** Registro do ripperdoc e das peças de implante. */
public final class ModCyber {
    public static final ResourceKey<EntityType<?>> RIPPERDOC_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, UcdmRpg.id("ripperdoc"));
    public static final EntityType<Ripperdoc> RIPPERDOC = EntityType.Builder
            .of(Ripperdoc::new, MobCategory.MISC).sized(0.6f, 1.95f).clientTrackingRange(10).build(RIPPERDOC_KEY);

    private static final Map<Implant, Item> ITEMS = new EnumMap<>(Implant.class);

    private ModCyber() {
    }

    public static Item item(Implant implant) {
        return ITEMS.get(implant);
    }

    public static void register() {
        Registry.register(BuiltInRegistries.ENTITY_TYPE, RIPPERDOC_KEY, RIPPERDOC);
        FabricDefaultAttributeRegistry.register(RIPPERDOC, Ripperdoc.attributes());
        for (Implant implant : Implant.values()) {
            ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, UcdmRpg.id("implant_" + implant.id()));
            ITEMS.put(implant, Registry.register(BuiltInRegistries.ITEM, key,
                    new Item(new Item.Properties().setId(key).stacksTo(1))));
        }
    }
}
