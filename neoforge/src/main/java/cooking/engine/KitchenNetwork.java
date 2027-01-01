package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

record KitchenNetwork(BlockPos pos,long version,long stationVersion,String line) implements CustomPacketPayload {
    private static final Type<KitchenNetwork> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"action"));
    static final StreamCodec<RegistryFriendlyByteBuf,KitchenNetwork> CODEC=StreamCodec.composite(
        BlockPos.STREAM_CODEC,KitchenNetwork::pos,ByteBufCodecs.VAR_LONG,KitchenNetwork::version,
        ByteBufCodecs.VAR_LONG,KitchenNetwork::stationVersion,
        ByteBufCodecs.stringUtf8(512),KitchenNetwork::line,KitchenNetwork::new);
    @Override public Type<KitchenNetwork> type(){return TYPE;}
    static void register(RegisterPayloadHandlersEvent event){
        event.registrar("3").playToServer(TYPE,CODEC,(request,context)->request.receive(context.player()));
    }
    void receive(net.minecraft.world.entity.player.Player player){
        var level=player.level();
        if(player.canInteractWithBlock(pos,0)&&level.hasChunkAt(pos)&&level.getBlockEntity(pos) instanceof KitchenEntity kitchen)
            kitchen.byRevision(version).act(player,version,stationVersion,line);
    }
    static void send(BlockPos pos,long version,long stationVersion,String line){PacketDistributor.sendToServer(new KitchenNetwork(pos,version,stationVersion,line));}
}
