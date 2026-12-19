
package dev.n0static.fakeplayers;

import com.mojang.authlib.GameProfile;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundRotateHeadPacket;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.network.ServerPlayerConnection;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

public final class NmsFakePlayer {

    private final ServerPlayer handle;
    private final ServerLevel level;

    public NmsFakePlayer(Player viewer, String name, Location location) {

        MinecraftServer server =
                ((CraftServer) Bukkit.getServer()).getServer();

        this.level =
                ((CraftWorld) location.getWorld()).getHandle();

        GameProfile profile =
                new GameProfile(UUID.randomUUID(), name);

        handle = new ServerPlayer(
                server,
                level,
                profile,
                ClientInformation.createDefault()
        );

        handle.setPos(
                location.getX(),
                location.getY(),
                location.getZ()
        );

        handle.setYRot(location.getYaw());
        handle.setXRot(location.getPitch());

        showTo(viewer);
    }

    public void showTo(Player viewer) {

        var viewerHandle =
                ((CraftPlayer) viewer).getHandle();

        var connection = viewerHandle.connection;

        connection.send(new ClientboundPlayerInfoUpdatePacket(
                ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER,
                handle
        ));

        ServerEntity tracker = new ServerEntity(
                level,
                handle,
                0,
                false,
                new ServerEntity.Synchronizer() {

                    @Override
                    public void sendToTrackingPlayers(
                            Packet<? super ClientGamePacketListener> packet) {
                        connection.send(packet);
                    }

                    @Override
                    public void sendToTrackingPlayersAndSelf(
                            Packet<? super ClientGamePacketListener> packet) {
                        connection.send(packet);
                    }

                    @Override
                    public void sendToTrackingPlayersFiltered(
                            Packet<? super ClientGamePacketListener> packet,
                            Predicate<ServerPlayer> predicate) {

                        if (predicate.test(viewerHandle)) {
                            connection.send(packet);
                        }
                    }
                },
                Set.<ServerPlayerConnection>of()
        );

        connection.send(new ClientboundAddEntityPacket(handle, tracker));

        connection.send(new ClientboundRotateHeadPacket(
                handle,
                (byte) (handle.getYRot() * 256F / 360F)
        ));
    }

    public void hideFrom(Player viewer) {

        var connection =
                ((CraftPlayer) viewer).getHandle().connection;

        connection.send(new ClientboundRemoveEntitiesPacket(
                handle.getId()
        ));

        connection.send(new ClientboundPlayerInfoRemovePacket(
                List.of(handle.getUUID())
        ));
    }

    public ServerPlayer getHandle() {
        return handle;
    }

    public UUID getUUID() {
        return handle.getUUID();
    }
}
