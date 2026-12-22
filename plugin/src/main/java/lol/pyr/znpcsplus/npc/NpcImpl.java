package lol.pyr.znpcsplus.npc;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import lol.pyr.znpcsplus.api.entity.EntityProperty;
import lol.pyr.znpcsplus.api.interaction.InteractionAction;
import lol.pyr.znpcsplus.api.npc.Npc;
import lol.pyr.znpcsplus.api.npc.NpcType;
import lol.pyr.znpcsplus.config.ConfigManager;
import lol.pyr.znpcsplus.entity.EntityPropertyImpl;
import lol.pyr.znpcsplus.entity.EntityPropertyRegistryImpl;
import lol.pyr.znpcsplus.entity.PacketEntity;
import lol.pyr.znpcsplus.hologram.HologramImpl;
import lol.pyr.znpcsplus.interaction.ClickRange;
import lol.pyr.znpcsplus.packets.PacketFactory;
import lol.pyr.znpcsplus.util.NpcLocation;
import lol.pyr.znpcsplus.util.Viewable;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

public class NpcImpl extends Viewable implements Npc {
    private static final List<String> SIZE_PROPERTIES = Arrays.asList("size", "cube_size");

    private final PacketFactory packetFactory;
    private String worldName;
    private PacketEntity entity;
    private NpcLocation location;
    private NpcTypeImpl type;
    private boolean enabled = true;
    private final HologramImpl hologram;
    private final UUID uuid;

    private final Map<EntityPropertyImpl<?>, Object> propertyMap = new ConcurrentHashMap<>();
    private final List<InteractionAction> actions = new CopyOnWriteArrayList<>();

    // Stored properties and actions that this server can't read, kept so that saving doesn't delete them
    private final Map<String, String> unreadProperties = new ConcurrentHashMap<>();
    private final List<String> unreadActions = new CopyOnWriteArrayList<>();

    private final Map<UUID, float[]> playerLookMap = new ConcurrentHashMap<>();

    private final EntityPropertyImpl<Double> attributeScaleProperty;
    private final List<EntityPropertyImpl<Integer>> sizeProperties = new ArrayList<>();

    protected NpcImpl(UUID uuid, EntityPropertyRegistryImpl propertyRegistry, ConfigManager configManager, LegacyComponentSerializer textSerializer, World world, NpcTypeImpl type, NpcLocation location, PacketFactory packetFactory) {
        this(uuid, propertyRegistry, configManager, packetFactory, textSerializer, world.getName(), type, location);
    }

    public NpcImpl(UUID uuid, EntityPropertyRegistryImpl propertyRegistry, ConfigManager configManager, PacketFactory packetFactory, LegacyComponentSerializer textSerializer, String world, NpcTypeImpl type, NpcLocation location) {
        this.packetFactory = packetFactory;
        this.worldName = world;
        this.type = type;
        this.location = location;
        this.uuid = uuid;
        entity = new PacketEntity(packetFactory, this, this, type.getType(), location);
        hologram = new HologramImpl(propertyRegistry, configManager, packetFactory, textSerializer, location.withY(location.getY() + type.getHologramOffset()));
        this.attributeScaleProperty = propertyRegistry.getByName("attribute_scale", Double.class);
        for (String name : SIZE_PROPERTIES) {
            EntityPropertyImpl<Integer> property = propertyRegistry.getByName(name, Integer.class);
            if (property != null) sizeProperties.add(property);
        }
    }

    public void setType(NpcTypeImpl type) {
        UNSAFE_hideAll();
        this.type = type;
        entity = new PacketEntity(packetFactory, this, this, type.getType(), location);
        hologram.setLocation(location.withY(location.getY() + type.getHologramOffset()));
        UNSAFE_showAll();
    }

    public void setType(NpcType type) {
        if (type == null) throw new IllegalArgumentException("Npc Type cannot be null");
        setType((NpcTypeImpl) type);
    }

    public NpcTypeImpl getType() {
        return type;
    }

    public PacketEntity getEntity() {
        return entity;
    }

    public NpcLocation getLocation() {
        return location;
    }

    public NpcLocation getLocation(Player player) {
        if (playerLookMap.containsKey(player.getUniqueId())) {
            float[] rotation = playerLookMap.get(player.getUniqueId());
            return location.withRotation(rotation[0], rotation[1]);
        }
        return location;
    }

    public @Nullable Location getBukkitLocation() {
        World world = getWorld();
        if (world == null) return null;
        return location.toBukkitLocation(world);
    }

    public void setLocation(NpcLocation location) {
        this.location = location;
        playerLookMap.clear();
        playerLookMap.putAll(getViewers().stream().collect(Collectors.toMap(Player::getUniqueId, player -> new float[]{location.getYaw(), location.getPitch()})));
        NpcLocation finalLocation = location;
        if (type.getType().isInstanceOf(EntityTypes.ENDER_DRAGON)) {
            finalLocation = finalLocation.withRotation(location.getYaw() + 180, location.getPitch());
        }
        entity.setLocation(finalLocation);
        hologram.setLocation(finalLocation.withY(finalLocation.getY() + type.getHologramOffset()));
    }

    public void setHeadRotation(Player player, float yaw, float pitch) {
        if (getHeadYaw(player) == yaw && getHeadPitch(player) == pitch) return;
        playerLookMap.put(player.getUniqueId(), new float[]{yaw, pitch});
        if (type.getType().isInstanceOf(EntityTypes.ENDER_DRAGON)) {
            yaw += 180;
            if (yaw > 360) yaw -= 360;
        }
        entity.setHeadRotation(player, yaw, pitch);
    }

    public void setHeadRotation(float yaw, float pitch) {
        for (Player player : getViewers()) {
            if (getHeadYaw(player) == yaw && getHeadPitch(player) == pitch) continue;
            playerLookMap.put(player.getUniqueId(), new float[]{yaw, pitch});
            float entityYaw = yaw;
            if (type.getType().isInstanceOf(EntityTypes.ENDER_DRAGON)) {
                entityYaw += 180;
                if (entityYaw > 360) entityYaw -= 360;
            }
            entity.setHeadRotation(player, entityYaw, pitch);
        }
    }

    public NpcLocation lookingAt(Location target, float yawOffset, float pitchOffset) {
        double scale = attributeScaleProperty != null && hasProperty(attributeScaleProperty) ? getProperty(attributeScaleProperty) : 1.0f;
        float eyeHeight = type.getEyeHeight();

        return location.lookingAt(target, scale, eyeHeight, yawOffset, pitchOffset);
    }

    public NpcLocation lookingAt(Player target, float yawOffset, float pitchOffset) {
        return lookingAt(target.getEyeLocation(), yawOffset, pitchOffset);
    }

    /**
     * @return the largest distance from which a player can click this npc
     */
    public double getClickRange() {
        double scale = attributeScaleProperty != null && hasProperty(attributeScaleProperty) ? getProperty(attributeScaleProperty) : 1;
        double size = 0;
        for (EntityPropertyImpl<Integer> property : sizeProperties) if (hasProperty(property)) size = Math.max(size, getProperty(property));
        return ClickRange.limit(type.getHologramOffset(), scale, size, Math.abs(hologram.getOffset()) + hologram.getHeight());
    }

    public float getHeadYaw(Player player) {
        return playerLookMap.getOrDefault(player.getUniqueId(), new float[]{location.getYaw(), location.getPitch()})[0];
    }

    public float getHeadPitch(Player player) {
        return playerLookMap.getOrDefault(player.getUniqueId(), new float[]{location.getYaw(), location.getPitch()})[1];
    }

    public HologramImpl getHologram() {
        return hologram;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) delete();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public UUID getUuid() {
        return uuid;
    }

    public @Nullable World getWorld() {
        return Bukkit.getWorld(worldName);
    }

    public String getWorldName() {
        return worldName;
    }

    @Override
    protected CompletableFuture<Void> UNSAFE_show(Player player) {
        playerLookMap.put(player.getUniqueId(), new float[]{location.getYaw(), location.getPitch()});
        return CompletableFuture.allOf(entity.spawn(player), hologram.show(player));
    }

    @Override
    protected void UNSAFE_hide(Player player) {
        playerLookMap.remove(player.getUniqueId());
        entity.despawn(player);
        hologram.hide(player);
    }

    @Override
    public void UNSAFE_removeViewer(Player player) {
        super.UNSAFE_removeViewer(player);
        playerLookMap.remove(player.getUniqueId());
    }

    private <T> void UNSAFE_refreshProperty(EntityPropertyImpl<T> property) {
        if (!type.isAllowedProperty(property)) return;
        for (Player viewer : getViewers()) {
            List<EntityData<?>> data = property.applyStandalone(viewer, entity, true);
            if (!data.isEmpty()) packetFactory.sendMetadata(viewer, entity, data);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getProperty(EntityProperty<T> key) {
        Object value = propertyMap.get((EntityPropertyImpl<?>) key);
        return value == null ? key.getDefaultValue() : (T) value;
    }

    public boolean hasProperty(EntityProperty<?> key) {
        return key != null && propertyMap.containsKey((EntityPropertyImpl<?>) key);
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> void setProperty(EntityProperty<T> key, T value) {
        // See https://github.com/Pyrbu/ZNPCsPlus/pull/129#issuecomment-1948777764
        Object val = value;
        if (val instanceof ItemStack) val = SpigotConversionUtil.fromBukkitItemStack((ItemStack) val);

        setProperty((EntityPropertyImpl<T>) key, (T) val);
    }

    @SuppressWarnings("unchecked")
    @Override
    public void setItemProperty(EntityProperty<?> key, ItemStack value) {
        setProperty((EntityPropertyImpl<com.github.retrooper.packetevents.protocol.item.ItemStack>) key, SpigotConversionUtil.fromBukkitItemStack(value));
    }

    @SuppressWarnings("unchecked")
    @Override
    public ItemStack getItemProperty(EntityProperty<?> key) {
        return SpigotConversionUtil.toBukkitItemStack(getProperty((EntityProperty<com.github.retrooper.packetevents.protocol.item.ItemStack>) key));
    }

    public <T> void setProperty(EntityPropertyImpl<T> key, T value) {
        if (key == null) return;
        unreadProperties.remove(key.getName());
        if (value == null || value.equals(key.getDefaultValue())) propertyMap.remove(key);
        else propertyMap.put(key, value);
        UNSAFE_refreshProperty(key);
    }

    @SuppressWarnings("unchecked")
    public <T> void UNSAFE_setProperty(EntityPropertyImpl<?> property, Object value) {
        setProperty((EntityPropertyImpl<T>) property, (T) value);
    }

    @SuppressWarnings("unchecked")
    public <T> void UNSAFE_setProperty(EntityProperty<?> property, Object value) {
        setProperty((EntityPropertyImpl<T>) property, (T) value);
    }

    public Set<EntityProperty<?>> getAllProperties() {
        return Collections.unmodifiableSet(propertyMap.keySet());
    }

    @Override
    public Set<EntityProperty<?>> getAppliedProperties() {
        return Collections.unmodifiableSet(propertyMap.keySet()).stream().filter(type::isAllowedProperty).collect(Collectors.toSet());
    }

    @Override
    public List<InteractionAction> getActions() {
        return Collections.unmodifiableList(actions);
    }

    @Override
    public void removeAction(int index) {
        actions.remove(index);
    }

    @Override
    public void addAction(InteractionAction action) throws IllegalArgumentException {
        if (action == null) throw new IllegalArgumentException("action can not be null");
        actions.add(action);
    }

    @Override
    public void clearActions() {
        actions.clear();
        unreadActions.clear();
    }

    @Override
    public void editAction(int index, InteractionAction action) throws IllegalArgumentException {
        if (action == null) throw new IllegalArgumentException("action can not be null");
        actions.set(index, action);
    }

    public void keepUnreadProperty(String name, String value) {
        unreadProperties.put(name, value);
    }

    public Map<String, String> getUnreadProperties() {
        return Collections.unmodifiableMap(unreadProperties);
    }

    public void keepUnreadAction(String action) {
        unreadActions.add(action);
    }

    public List<String> getUnreadActions() {
        return Collections.unmodifiableList(unreadActions);
    }

    @Override
    public int getPacketEntityId() {
        return entity.getEntityId();
    }

    public void setWorld(World world) {
        if (world == null) throw new IllegalArgumentException("world can not be null");
        delete();
        this.worldName = world.getName();
    }

    public void setWorld(String name) {
        if (name == null) throw new IllegalArgumentException("world name can not be null");
        delete();
        this.worldName = name;
    }

    public void swingHand(boolean offHand) {
        for (Player viewer : getViewers()) entity.swingHand(viewer, offHand);
    }

    @Override
    public @NotNull List<Integer> getPassengers() {
        return entity.getPassengers();
    }

    @Override
    public void addPassenger(int entityId) {
        entity.addPassenger(entityId);
    }

    @Override
    public void removePassenger(int entityId) {
        entity.removePassenger(entityId);
    }

    @Override
    public @Nullable Integer getVehicleId() {
        return entity.getVehicleId();
    }

    @Override
    public void setVehicleId(Integer vehicleId) {
        entity.setVehicleId(vehicleId);
    }
}
