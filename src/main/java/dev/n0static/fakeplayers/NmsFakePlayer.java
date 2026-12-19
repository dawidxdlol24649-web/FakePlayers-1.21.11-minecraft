
package dev.n0static.fakeplayers;

import com.mojang.authlib.GameProfile;

import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;

import net.minecraft.network.Connection;
import net.minecraft.network.PacketFlow;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ClientInformation;

import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import net.minecraft.world.phys.Vec3;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.CreatureSpawnEvent;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.UUID;

public final class NmsFakePlayer {

    private final ServerPlayer handle;
    private final ServerLevel level;
    private final EmptyConnection connection;

    private boolean removed = false;

    public NmsFakePlayer(Player viewer, String name, Location location) {

        if (name == null || !name.matches("[A-Za-z0-9_]{1,16}")) {
            throw new IllegalArgumentException("Invalid fake player name: " + name);
        }

        MinecraftServer server = Bukkit.getServer()
                .getServer();

        this.level = ((CraftWorld) location.getWorld()).getHandle();

        GameProfile profile = new GameProfile(
                UUID.randomUUID(),
                name
        );

        this.handle = new Body(
                server,
                level,
                profile,
                ClientInformation.createDefault()
        );

        this.connection = new EmptyConnection();
        this.connection.owner(handle.getId());

        handle.connection = new ServerGamePacketListenerImpl(
                server,
                connection,
                handle,
                CommonListenerCookie.createInitial(profile, false)
        );

        handle.snapTo(
                location.getX(),
                location.getY(),
                location.getZ(),
                location.getYaw(),
                location.getPitch()
        );

        handle.setYHeadRot(location.getYaw());

        // Profile musi dotrzeć przed dodaniem encji do świata.
        for (Player online : Bukkit.getOnlinePlayers()) {
            showTo(online);
        }

        boolean spawned = level.addFreshEntity(
                handle,
                CreatureSpawnEvent.SpawnReason.CUSTOM
        );

        if (!spawned) {
            hideFromAll();
            connection.close();
            throw new IllegalStateException(
                    "Fake player spawn was cancelled: " + name
            );
        }

        // Fake player nie może być liczony jako prawdziwy gracz.
        level.players().remove(handle);

        // Symulujemy zakończenie ładowania klienta.
        handle.connection.handleAcceptPlayerLoad(
                new ServerboundPlayerLoadedPacket()
        );
    }

    public void showTo(Player viewer) {

        if (removed || viewer == null || !viewer.isOnline()) {
            return;
        }

        var viewerHandle = ((CraftPlayer) viewer).getHandle();

        viewerHandle.connection.send(
                ClientboundPlayerInfoUpdatePacket
                        .createSinglePlayerInitializing(handle, false)
        );
    }

    public void hideFrom(Player viewer) {

        if (viewer == null || !viewer.isOnline()) {
            return;
        }

        var viewerHandle = ((CraftPlayer) viewer).getHandle();

        viewerHandle.connection.send(
                new ClientboundRemoveEntitiesPacket(handle.getId())
        );

        viewerHandle.connection.send(
                new ClientboundPlayerInfoRemovePacket(
                        List.of(handle.getUUID())
                )
        );

        if (!removed) {
            removed = true;
            handle.discard();
            connection.close();
        }
    }

    private void hideFromAll() {
        for (Player online : Bukkit.getOnlinePlayers()) {
            var viewerHandle = ((CraftPlayer) online).getHandle();

            viewerHandle.connection.send(
                    new ClientboundPlayerInfoRemovePacket(
                            List.of(handle.getUUID())
                    )
            );
        }
    }

    public ServerPlayer getHandle() {
        return handle;
    }

    public UUID getUUID() {
        return handle.getUUID();
    }

    private static final class EmptyConnection extends Connection {

        private int ownerId = Integer.MIN_VALUE;
        private Vec3 pendingMotion;

        EmptyConnection() {
            super(PacketFlow.SERVERBOUND);

            this.channel = new EmbeddedChannel();
            this.address = new InetSocketAddress("127.0.0.1", 0);
        }

        void owner(int entityId) {
            this.ownerId = entityId;
        }

        Vec3 takePendingMotion() {
            Vec3 motion = pendingMotion;
            pendingMotion = null;
            return motion;
        }

        @Override
        public void send(Packet<?> packet) {
            capture(packet);
        }

        @Override
        public void send(
                Packet<?> packet,
                ChannelFutureListener listener
        ) {
            capture(packet);
        }

        @Override
        public void send(
                Packet<?> packet,
                ChannelFutureListener listener,
                boolean flush
        ) {
            capture(packet);
        }

        private void capture(Packet<?> packet) {
            if (packet instanceof ClientboundSetEntityMotionPacket motion
                    && motion.getId() == ownerId) {
                pendingMotion = motion.getMovement();
            }
        }

        @Override
        public void flushChannel() {
            // Fake player nie ma prawdziwego klienta.
        }

        @Override
        public boolean isConnected() {
            return true;
        }

        void close() {
            if (channel != null) {
                channel.close();
            }
        }
    }

    private static final class Body extends ServerPlayer {

        Body(
                MinecraftServer server,
                ServerLevel level,
                GameProfile profile,
                ClientInformation info
        ) {
            super(server, level, profile, info);
        }

        @Override
        public boolean isClientAuthoritative() {
            return false;
        }

        @Override
        public Vec3 getKnownMovement() {
            return getDeltaMovement();
        }

        @Override
        public Vec3 getKnownSpeed() {
            return getDeltaMovement();
        }
    }
}
