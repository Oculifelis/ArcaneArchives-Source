package com.aranaira.arcanearchives.testing.data;

import static com.aranaira.arcanearchives.testing.data.GemcutterDataChecks.*;

import com.aranaira.arcanearchives.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.*;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fluids.capability.templates.FluidTank;

/** Trying an Amphora out must not move fluid. Not built for 26.x, where fluid moves in transactions. */
final class AmphoraChecks {
    private static final BlockPos POSITION=new BlockPos(0,100,12);

    static void run(MinecraftServer server,ServerPlayer player){
        var level=server.overworld();
        try{
            level.setBlockAndUpdate(POSITION,AA.block("radiant_tank").defaultBlockState());
            var tank=(ArchiveBlockEntity)level.getBlockEntity(POSITION);tank.owner=player.getUUID();
            var amphora=AA.stack("radiant_amphora");
            check("amphora_fill_trial_moves_nothing",()->{
                require(Amphora.bind(player,amphora,tank),"the Amphora did not link");
                var source=new FluidTank(8000);source.fill(new FluidStack(Fluids.WATER,8000),FluidAction.EXECUTE);
                require(FluidUtil.tryFillContainer(amphora,source,1000,null,false).isSuccess(),"the trial was refused");
                require(tank.tank.getFluidAmount()==0&&source.getFluidAmount()==8000,"the trial filled the tank to "+tank.tank.getFluidAmount());
                require(FluidUtil.tryFillContainer(amphora,source,1000,null,true).isSuccess(),"the real fill was refused");
                require(tank.tank.getFluidAmount()==1000&&source.getFluidAmount()==7000,"the real fill left "+tank.tank.getFluidAmount()+" and "+source.getFluidAmount());
            });
            check("amphora_drain_trial_moves_nothing",()->{
                var tag=StackData.data(amphora);tag.putBoolean("EmptyMode",true);StackData.data(amphora,tag);
                var target=new FluidTank(8000);
                require(FluidUtil.tryEmptyContainer(amphora,target,400,null,false).isSuccess(),"the trial was refused");
                require(tank.tank.getFluidAmount()==1000&&target.getFluidAmount()==0,"the trial left "+tank.tank.getFluidAmount()+" in the tank");
                require(FluidUtil.tryEmptyContainer(amphora,target,400,null,true).isSuccess(),"the real drain was refused");
                require(tank.tank.getFluidAmount()==600&&target.getFluidAmount()==400,"the real drain left "+tank.tank.getFluidAmount()+" and "+target.getFluidAmount());
            });
        }finally{level.removeBlock(POSITION,false);}
    }
}
