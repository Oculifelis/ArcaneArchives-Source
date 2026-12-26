package com.aranaira.arcanearchives;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.*;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

/** Player diagnostics act only on the caller's own network, including offline members. */
@net.neoforged.fml.common.EventBusSubscriber(modid=AA.ID)
public final class ArchiveCommands {
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        var dispatcher=event.getDispatcher();
        var root=Commands.literal("arcanearchives").then(hive()).then(rebuild());
        if(ArchiveModules.BRAZIER)root.then(brazier());
        dispatcher.register(root);
        // The original short names stay as aliases.
        dispatcher.register(hive());dispatcher.register(rebuild());
        if(ArchiveModules.BRAZIER)dispatcher.register(brazier());
    }
    private static LiteralArgumentBuilder<CommandSourceStack> hive(){
        return Commands.literal("hive").executes(ctx->describe(ctx.getSource().getPlayerOrException()))
            .then(Commands.literal("expel").then(Commands.argument("uuid",StringArgumentType.word()).executes(ArchiveCommands::expel)));
    }
    private static LiteralArgumentBuilder<CommandSourceStack> rebuild(){
        return Commands.literal("rebuild_network").executes(ctx->{
            var player=ctx.getSource().getPlayerOrException();int count=NetworkData.get(player.level()).rebuild(ctx.getSource().getServer(),player.getUUID());
            player.sendSystemMessage(ArchiveText.of("command.rebuilt",count));return count;
        });
    }
    private static LiteralArgumentBuilder<CommandSourceStack> brazier(){
        return Commands.literal("brazier").executes(ctx->routes(ctx.getSource().getPlayerOrException()));
    }
    private static int expel(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        var player=ctx.getSource().getPlayerOrException();java.util.UUID member;
        try{member=java.util.UUID.fromString(StringArgumentType.getString(ctx,"uuid"));}
        catch(IllegalArgumentException invalid){player.sendSystemMessage(ArchiveText.of("command.bad_uuid"));return 0;}
        int writ=-1;for(int i=0;i<36;i++)if(player.getInventory().getItem(i).is(AA.item("writ_expulsion"))){writ=i;break;}
        if(writ<0){player.sendSystemMessage(ArchiveText.of("command.need_writ"));return 0;}
        if(!NetworkData.get(player.level()).expel(player.getUUID(),member)){player.sendSystemMessage(ArchiveText.of("command.not_owner"));return 0;}
        player.getInventory().getItem(writ).shrink(1);player.sendSystemMessage(ArchiveText.original("network.hive.successfully_remove_player"));return 1;
    }
    private static int routes(ServerPlayer player){
        var stack=player.getMainHandItem();if(stack.isEmpty()){player.sendSystemMessage(ArchiveText.of("command.hold_item"));return 0;}
        var source=new ArchiveBlockEntity(player.blockPosition(),AA.block("brazier_of_hoarding").defaultBlockState());source.setLevel(player.level());source.owner=player.getUUID();
        var targets=NetworkData.get(player.level()).brazierTargets(source,stack);
        player.sendSystemMessage(ArchiveText.of("command.candidates",targets.size()));
        for(int i=0;i<Math.min(64,targets.size());i++){var tile=targets.get(i);player.sendSystemMessage(ArchiveText.of("command.candidate",tile.blockName(),tile.getBlockPos().toShortString(),NetworkData.routingWeight(tile,stack)));}
        return targets.size();
    }
    private static int describe(ServerPlayer player){
        var data=NetworkData.get(player.level());var owner=data.network(player.getUUID());var members=data.members(player.getUUID());
        player.sendSystemMessage(ArchiveText.of("command.network",owner.toString(),members.size(),data.nodes(player.getUUID()).size()));
        for(var member:members)player.sendSystemMessage(ArchiveText.of("command.member",member.toString()));
        return members.size();
    }
}
