package com.ashley.cplots.packet;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
public final class NetworkEvent {
    public static final class Context {
        private final IPayloadContext context;
        public Context(IPayloadContext context) { this.context = context; }
        public void enqueueWork(Runnable work) { context.enqueueWork(work); }
        public ServerPlayer getSender() { return context.player() instanceof ServerPlayer player ? player : null; }
        public void setPacketHandled(boolean handled) { }
    }
}
