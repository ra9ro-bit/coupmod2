package com.example.coupmod;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(CoupMod.MODID)
public class CoupMod {
    public static final String MODID = "coupmod";

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    private static final List<RegistryObject<Item>> ALL = new ArrayList<>();

    public static final RegistryObject<EntityType<SoldierEntity>> SOLDIER = ENTITIES.register("soldier",
            () -> EntityType.Builder.<SoldierEntity>of(SoldierEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f).clientTrackingRange(10).build("soldier"));
    public static final RegistryObject<MenuType<HubMenu>> HUB = MENUS.register("hub",
            () -> IForgeMenuType.create((id, inv, buf) -> new HubMenu(id, buf.readNbt())));

    static { item("coup_banner", () -> new CommandItem(true)); item("ruler_book", () -> new CommandItem(false)); }

    // порядок оружия и брони совпадает с магазином (War.SHOP)
    public static final RegistryObject<Item> PISTOL = item("pistol", () -> new GunItem(5, 8, 1, 0.01, 40, false));
    public static final RegistryObject<Item> RIFLE = item("rifle", () -> new GunItem(7, 7, 1, 0.01, 64, false));
    public static final RegistryObject<Item> MACHINE_GUN = item("machine_gun", () -> new GunItem(4, 2, 1, 0.05, 48, false));
    public static final RegistryObject<Item> SHOTGUN = item("shotgun", () -> new GunItem(3, 22, 7, 0.09, 20, false));
    public static final RegistryObject<Item> SNIPER = item("sniper", () -> new GunItem(22, 35, 1, 0.0, 120, false));
    public static final RegistryObject<Item> ROCKET = item("rocket_launcher", () -> new GunItem(0, 60, 1, 0.0, 80, true));
    public static final RegistryObject<Item> KNIFE = item("knife",
            () -> new SwordItem(Tiers.IRON, 3, -1.6f, new Item.Properties()));
    public static final RegistryObject<Item> BORDER_POST = item("border_post", BorderPostItem::new);
    public static final RegistryObject<Item> MEDKIT = item("medkit", MedkitItem::new);
    public static final RegistryObject<Item> HELMET = armor("military_helmet", ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> VEST = armor("military_vest", ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> PANTS = armor("military_pants", ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> BOOTS = armor("military_boots", ArmorItem.Type.BOOTS);

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.coupmod"))
                .icon(() -> new ItemStack(RIFLE.get()))
                .displayItems((params, out) -> ALL.forEach(i -> out.accept(i.get())))
                .build());
    }

    private static RegistryObject<Item> item(String name, Supplier<Item> s) {
        RegistryObject<Item> r = ITEMS.register(name, s);
        ALL.add(r);
        return r;
    }

    private static RegistryObject<Item> armor(String name, ArmorItem.Type type) {
        return item(name, () -> new ArmorItem(MilitaryArmor.INSTANCE, type, new Item.Properties()));
    }

    public CoupMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        MENUS.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(SOLDIER.get(), SoldierEntity.attributes().build()));
    }
}
