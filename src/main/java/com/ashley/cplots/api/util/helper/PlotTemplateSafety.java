package com.ashley.cplots.api.util.helper;

import com.ashley.cplots.main.CPlots;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Inspect saved templates before vanilla can replace unknown blocks/items with air. */
public final class PlotTemplateSafety {
    private static final Set<String> reported = new HashSet<>();
    private static final Set<String> STACK_FIELDS = Set.of("item", "stack", "itemstack", "item_stack");
    private static final Set<String> EQUIPMENT_FIELDS = Set.of("Item", "ArmorItem", "SaddleItem", "DecorItem", "body_armor_item");
    public static volatile long resourceRevision;
    public static java.nio.file.Path file(ServerLevel level, ResourceLocation id) {
        return level.getServer().getWorldPath(LevelResource.ROOT).resolve("generated")
                .resolve(id.getNamespace()).resolve("structures").resolve(id.getPath() + ".nbt");
    }
    public static boolean hasSource(ServerLevel level, ResourceLocation id) {
        return Files.isRegularFile(file(level, id)) || level.getServer().getResourceManager()
                .getResource(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "structure/" + id.getPath() + ".nbt")).isPresent();
    }
    public static boolean canRead(ServerLevel level, ResourceLocation id) {
        try {
            var file = file(level, id);
            CompoundTag tag;
            if (Files.isRegularFile(file)) tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            else {
                var resource = level.getServer().getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "structure/" + id.getPath() + ".nbt"));
                if (resource.isEmpty()) return true; // Structure manager will report absence.
                try (var input = resource.get().open()) { tag = NbtIo.readCompressed(input, NbtAccounter.unlimitedHeap()); }
            }
            validateSnapshot(tag, level);
            return true;
        } catch (Exception error) {
            String message = level.dimension().location() + " " + id + ": " + error.getMessage();
            if (reported.add(message)) CPlots.LOGGER.error("Plot reset refused; original template preserved: {}", message);
            return false;
        }
    }
    /** The same checks apply before committing a capture and before changing the world. */
    public static void validateSnapshot(CompoundTag tag, ServerLevel level) {
        validateStructure(tag);
        ListTag blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i);
            CompoundTag entity = block.getCompound("nbt");
            String path = "blocks[" + i + "].nbt";
            String owner = "block entity " + entity.getString("id") + " at template position " + block.get("pos");
            if (entity.contains("id", Tag.TAG_STRING)) {
                ResourceLocation type = ResourceLocation.tryParse(entity.getString("id"));
                if (type == null || !BuiltInRegistries.BLOCK_ENTITY_TYPE.containsKey(type))
                    throw invalid("Unresolved block entity " + entity.getString("id"), owner, path);
            }
            validate(entity, level, Context.DATA, owner, path);
        }
        ListTag entities = tag.getList("entities", Tag.TAG_COMPOUND);
        for (int i = 0; i < entities.size(); i++) {
            CompoundTag entity = entities.getCompound(i);
            CompoundTag data = entity.getCompound("nbt");
            validate(data, level, Context.ENTITY,
                    "template position " + entity.get("pos"), "entities[" + i + "].nbt");
        }
    }
    /** Commit only complete validated bytes. Failure leaves the previous file/cache usable. */
    public static void writeSnapshot(ServerLevel level, ResourceLocation id, CompoundTag tag) throws java.io.IOException {
        validateSnapshot(tag, level);
        var target = file(level, id);
        Files.createDirectories(target.getParent());
        var temporary = Files.createTempFile(target.getParent(), target.getFileName() + ".", ".tmp");
        try {
            NbtIo.writeCompressed(tag, temporary);
            Files.move(temporary, target, java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } finally {
            // A cleanup error cannot turn a committed snapshot into a reported failure.
            try { Files.deleteIfExists(temporary); } catch (java.io.IOException ignored) { }
        }
    }
    /** Check vanilla's placement prerequisites and indices before any world cleanup. */
    public static void validateStructure(CompoundTag tag) {
        ListTag size = tag.getList("size", Tag.TAG_INT);
        if (size.size() != 3 || size.getInt(0) < 1 || size.getInt(1) < 1 || size.getInt(2) < 1)
            throw new IllegalArgumentException("Invalid snapshot dimensions");
        ListTag blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
        if (blocks.isEmpty() && tag.getList("entities", Tag.TAG_COMPOUND).isEmpty())
            throw new IllegalArgumentException("Snapshot has no placeable blocks or entities");
        for (Tag raw : tag.getList("entities", Tag.TAG_COMPOUND)) {
            CompoundTag entity = (CompoundTag) raw;
            if (!entity.contains("nbt", Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Snapshot entity has no saved data");
            validateEntity(entity.getCompound("nbt"));
        }
        java.util.List<ListTag> palettes = new java.util.ArrayList<>();
        if (tag.contains("palettes", Tag.TAG_LIST)) {
            for (Tag palette : tag.getList("palettes", Tag.TAG_LIST)) palettes.add((ListTag) palette);
        } else palettes.add(tag.getList("palette", Tag.TAG_COMPOUND));
        if (palettes.isEmpty()) throw new IllegalArgumentException("Snapshot has no palettes");
        for (ListTag palette : palettes) {
            validatePalette(palette);
            for (Tag raw : blocks) {
                CompoundTag block = (CompoundTag) raw;
                ListTag pos = block.getList("pos", Tag.TAG_INT);
                if (pos.size() != 3 || pos.getInt(0) < 0 || pos.getInt(0) >= size.getInt(0)
                        || pos.getInt(1) < 0 || pos.getInt(1) >= size.getInt(1)
                        || pos.getInt(2) < 0 || pos.getInt(2) >= size.getInt(2))
                    throw new IllegalArgumentException("Snapshot block is outside its bounds");
                if (!block.contains("state", Tag.TAG_INT) || block.getInt("state") < 0 || block.getInt("state") >= palette.size())
                    throw new IllegalArgumentException("Snapshot block has an invalid palette index");
            }
        }
    }
    private static void validateEntity(CompoundTag tag) {
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("id"));
        if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)
                || !BuiltInRegistries.ENTITY_TYPE.get(id).canSerialize())
            throw new IllegalArgumentException("Unresolved/unsaveable entity " + tag.getString("id"));
        if (tag.contains("Passengers")) {
            if (!(tag.get("Passengers") instanceof ListTag passengers)
                    || !passengers.isEmpty() && passengers.getElementType() != Tag.TAG_COMPOUND)
                throw new IllegalArgumentException("Invalid saved entity passengers");
            for (Tag passenger : passengers) validateEntity((CompoundTag) passenger);
        }
    }
    private static void validatePalette(ListTag palette) {
        for (Tag raw : palette) {
            String name = ((CompoundTag) raw).getString("Name");
            ResourceLocation block = ResourceLocation.tryParse(name);
            if (block == null || !BuiltInRegistries.BLOCK.containsKey(block)) throw new IllegalArgumentException("Unresolved block " + name);
        }
    }
    private enum Context { DATA, ENTITY, ITEM, OPTIONAL_ITEM, ITEM_LIST, OPTIONAL_ITEM_LIST, ENTITY_LIST, COMPONENTS }

    /** Context, not an id/count-shaped compound, establishes that data is an item stack. */
    private static void validate(Tag raw, ServerLevel level, Context context, String owner, String path) {
        if (context == Context.ITEM_LIST || context == Context.OPTIONAL_ITEM_LIST || context == Context.ENTITY_LIST) {
            if (!(raw instanceof ListTag list) || !list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND)
                throw invalid(context == Context.ENTITY_LIST ? "Invalid saved entity passengers" : "Invalid item list", owner, path);
            for (int i = 0; i < list.size(); i++)
                validate(list.get(i), level, context == Context.ENTITY_LIST ? Context.ENTITY
                        : context == Context.ITEM_LIST ? Context.ITEM : Context.OPTIONAL_ITEM, owner, path + "[" + i + "]");
            return;
        }
        boolean item = context == Context.ITEM || context == Context.OPTIONAL_ITEM;
        if (item && !(raw instanceof CompoundTag)) throw invalid("Invalid saved item data", owner, path);
        if (raw instanceof CompoundTag tag) {
            if (context == Context.ENTITY)
                owner = "entity " + tag.getString("id") + " (within " + owner + ")";
            // Mod item handlers can use their own list names, but still write a slot-indexed stack.
            item |= (tag.contains("Slot", Tag.TAG_ANY_NUMERIC) || tag.contains("slot", Tag.TAG_ANY_NUMERIC)) && tag.contains("id", Tag.TAG_STRING)
                    && (tag.contains("count") || tag.contains("Count"));
            for (String key : tag.getAllKeys()) {
                Context child = Context.DATA;
                if (context == Context.COMPONENTS) {
                    child = switch (key) {
                        case "minecraft:bundle_contents", "minecraft:charged_projectiles" -> Context.ITEM_LIST;
                        // Container entries wrap the stack in an 'item' field alongside 'slot'.
                        default -> Context.DATA;
                    };
                } else {
                    String field = key.toLowerCase(Locale.ROOT);
                    if (field.equals("items") || field.equals("inventory") && tag.get(key) instanceof ListTag) child = Context.ITEM_LIST;
                    else if (STACK_FIELDS.contains(field) && tag.get(key) instanceof CompoundTag stack
                            && (stack.isEmpty() || stack.contains("id") || stack.contains("count") || stack.contains("Count")))
                        child = Context.OPTIONAL_ITEM;
                    if (context == Context.ENTITY) {
                        if (key.equals("HandItems") || key.equals("ArmorItems")) child = Context.OPTIONAL_ITEM_LIST;
                        else if (EQUIPMENT_FIELDS.contains(key)) child = Context.OPTIONAL_ITEM;
                        else if (key.equals("Passengers")) child = Context.ENTITY_LIST;
                    }
                    if (item && key.equals("components")) child = Context.COMPONENTS;
                    // Legacy stacks may contain a complete entity, without a Pos field.
                    else if (key.equals("EntityTag")) child = Context.ENTITY;
                }
                validate(tag.get(key), level, child, owner, path + "." + key);
            }
            // Descend first so an invalid nested stack reports its own path, not just its outer container.
            if (item) validateItem(tag, level, context == Context.OPTIONAL_ITEM, owner, path);
        } else if (raw instanceof ListTag list) {
            for (int i = 0; i < list.size(); i++) validate(list.get(i), level, Context.DATA, owner, path + "[" + i + "]");
        }
    }
    private static void validateItem(CompoundTag item, ServerLevel level, boolean allowEmpty, String owner, String path) {
        if (allowEmpty && item.isEmpty()) return;
        if (!item.contains("count", Tag.TAG_INT)
                || ItemStack.CODEC.parse(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), item).result().isEmpty())
            throw invalid("Unresolved/unconverted inventory item " + item.getString("id"), owner, path);
    }
    private static IllegalArgumentException invalid(String message, String owner, String path) {
        return new IllegalArgumentException(message + " in " + owner + " at NBT " + path);
    }
}
