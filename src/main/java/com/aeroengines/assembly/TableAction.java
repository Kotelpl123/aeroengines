package com.aeroengines.assembly;

import com.aeroengines.AeroEngines;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

/**
 * Something done to the engine through the table's screen, with whatever is on the mouse pointer.
 *
 * @param place  of the current step
 * @param hole   of that place; negative for the place itself
 * @param value  how tight a bolt has become
 * @param engine which one to begin
 */
public record TableAction(Kind kind, int place, int hole, float value, @Nullable ResourceLocation engine) implements CustomPacketPayload {
    public enum Kind {
        BEGIN, LOAD, PUT, SCREW_IN, TURN, TAKE_OUT, REOPEN, PROCEED, DISMANTLE, TAKE
    }

    public static final Type<TableAction> TYPE = new Type<>(AeroEngines.id("table_action"));
    private static final StreamCodec<FriendlyByteBuf, TableAction> CODEC = StreamCodec.of((out, a) -> {
        out.writeEnum(a.kind);
        out.writeVarInt(a.place);
        out.writeVarInt(a.hole);
        out.writeFloat(a.value);
        out.writeNullable(a.engine, FriendlyByteBuf::writeResourceLocation);
    }, in -> new TableAction(in.readEnum(Kind.class), in.readVarInt(), in.readVarInt(), in.readFloat(), in.readNullable(FriendlyByteBuf::readResourceLocation)));

    public TableAction(Kind kind) {
        this(kind, -1, -1, 0, null);
    }

    public TableAction(Kind kind, int place, int hole) {
        this(kind, place, hole, 0, null);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("3").playToServer(TYPE, CODEC, TableAction::handle);
    }

    public void handle(IPayloadContext context) {
        Player player = context.player();
        if (!player.isSpectator() && player.containerMenu instanceof AssemblyMenu menu && menu.stillValid(player)) {
            apply(menu.table, menu.hand(), player);
        }
    }

    private void apply(AssemblyTableBlockEntity table, Hand hand, Player player) {
        switch (kind) {
            case BEGIN -> {
                if (engine != null) {
                    table.begin(engine);
                }
            }
            case LOAD -> table.load(hand);
            case PUT -> table.put(place, hand, player);
            case SCREW_IN -> table.screwIn(place, hole, hand, player);
            case TURN -> table.turn(place, hole, value, hand, player);
            case TAKE_OUT -> table.takeOut(place, hole, hand, player);
            case REOPEN -> table.reopen();
            case PROCEED -> table.proceed();
            case DISMANTLE -> {
                if (table.isEmpty()) { // nothing is taken apart at one blow
                    table.dismantle(player);
                }
            }
            case TAKE -> table.take(hand, player);
        }
    }

    @Override
    public Type<TableAction> type() {
        return TYPE;
    }
}
