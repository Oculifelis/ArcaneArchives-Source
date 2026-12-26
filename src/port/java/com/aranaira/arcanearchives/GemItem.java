package com.aranaira.arcanearchives;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;

public final class GemItem extends Item {
    public final String name;
    public GemItem(String name,Properties properties){super(properties);this.name=name;}
    public static int maximum(ItemStack s){
        return ArchiveData.maximum(((GemItem)s.getItem()).name,(StackData.data(s).getIntOr("upgrades",0)&2)!=0);
    }
    public static int charge(ItemStack s){CompoundTag t=StackData.data(s);return t.contains("charge")?Math.max(0,Math.min(maximum(s),t.getIntOr("charge",0))):maximum(s);}
    public static void restore(ItemStack s,int amount){CompoundTag t=StackData.data(s);t.putInt("charge",amount<0?maximum(s):Math.min(maximum(s),charge(s)+amount));StackData.data(s,t);SocketMenu.saveGemToParent(s);}
    public static void consume(ItemStack s,int amount){CompoundTag t=StackData.data(s);t.putInt("charge",Math.max(0,charge(s)-amount));StackData.data(s,t);SocketMenu.saveGemToParent(s);}
    public static boolean active(ItemStack s){return StackData.data(s).getBooleanOr("toggle",false)&&charge(s)>0;}
    public static void toggle(ItemStack s,boolean value){CompoundTag t=StackData.data(s);t.putBoolean("toggle",value);StackData.data(s,t);SocketMenu.saveGemToParent(s);}
    /** A charge change is not a new item, so the hand stays still. */
    @Override public boolean shouldCauseReequipAnimation(ItemStack before,ItemStack after,boolean slotChanged){return slotChanged||before.getItem()!=after.getItem();}
    @Override public boolean isBarVisible(ItemStack stack){return charge(stack)<maximum(stack);}
    @Override public int getBarWidth(ItemStack stack){return Math.round(13f*charge(stack)/maximum(stack));}
    @Override public int getBarColor(ItemStack stack){return 0x9c6ada;}
    @Override public void appendHoverText(ItemStack stack,Item.TooltipContext tooltipLevel,net.minecraft.world.item.component.TooltipDisplay display,java.util.function.Consumer<net.minecraft.network.chat.Component> lines,TooltipFlag flag){
        lines.accept(ArchiveText.original("tooltip.gemcharge").append(": "+charge(stack)+" / "+maximum(stack)));
        if(Set.of("murdergleam","slaughtergleam","salvegleam","stormway").contains(name))lines.accept(ArchiveText.of("gem.toggle_hint"));
    }
    public static boolean recharge(Player p,ItemStack s){
        GemItem item=(GemItem)s.getItem();if(charge(s)>0)return false;
        var fuel=ArchiveData.recharge(item.name);
        if(fuel==null)return false;
        for(int i=0;i<p.getInventory().getContainerSize();i++){
            ItemStack found=p.getInventory().getItem(i);
            if(fuel.matches(found)){
                int count=Math.min(fuel.count(),found.getCount());
                found.shrink(count);restore(s,fuel.full()?-1:count*fuel.perItem());
                if(fuel.returns()!=null){ItemStack left=new ItemStack(fuel.returns(),count);if(!p.getInventory().add(left))p.drop(left,false,net.minecraft.util.Prediction.SERVER_ONLY);}
                GemSounds.play(p,item.name);return true;
            }
        }return false;
    }
    @Override public boolean onEntityItemUpdate(ItemStack stack,net.minecraft.world.entity.item.ItemEntity entity){
        if(!entity.level().isClientSide()){
            if(name.equals("mountaintear")&&entity.isInLava()||name.equals("rivertear")&&entity.isInWater()||name.equals("stormway")&&entity.level().isRainingAt(entity.blockPosition()))restore(stack,-1);
        }return false;
    }
    @Override public InteractionResult use(Level level,Player p,InteractionHand hand){
        ItemStack s=p.getItemInHand(hand);
        if(level.isClientSide())return InteractionResult.SUCCESS;
        if(recharge(p,s))return InteractionResult.CONSUME;
        if(Set.of("murdergleam","slaughtergleam","salvegleam","stormway").contains(name)&&p.isShiftKeyDown()){
            toggle(s,!active(s));ArchiveItem.tell(p,ArchiveText.of(active(s)?"gem.on":"gem.off",s.getHoverName()));return InteractionResult.CONSUME;
        }
        if(charge(s)<=0)return InteractionResult.FAIL;
        int spent=0;
        if(name.equals("agegleam")){
            for(AgeableMob mob:level.getEntitiesOfClass(AgeableMob.class,p.getBoundingBox().inflate(3.5))){
                if(mob.isBaby()){mob.setAge(mob.getAge()+8000);spent++;}
            }
        }else if(name.equals("cleansegleam")){
            List<LivingEntity> targets=p.isShiftKeyDown()?level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(3.5)):List.of(p);
            for(LivingEntity target:targets){
                spent+=GemRules.cleanse(target,(StackData.data(s).getIntOr("upgrades",0)&1)!=0);
            }
        }else if(name.equals("switchgleam")){
            Vec3 start=p.getEyePosition(),end=start.add(p.getLookAngle().scale(40));
            var ray=ProjectileUtil.getEntityHitResult(p,start,end,p.getBoundingBox().expandTowards(p.getLookAngle().scale(40)).inflate(1),e->e instanceof LivingEntity&&e!=p,1600);
            if(ray!=null){Entity target=ray.getEntity();Vec3 old=p.position();p.teleportTo(target.getX(),target.getY(),target.getZ());target.teleportTo(old.x,old.y,old.z);spent=0;}
        }else if(Set.of("rivertear","mountaintear","phoenixway","stormway","parchtear").contains(name)){
            HitResult hit=p.pick(name.equals("stormway")?30:40,1,name.equals("parchtear"));
            if(hit.getType()==HitResult.Type.BLOCK&&hit instanceof BlockHitResult ray){
                BlockPos pos=ray.getBlockPos().relative(ray.getDirection());
                if(level.hasChunkAt(pos)&&level.mayInteract(p,pos)&&p.mayUseItemAt(pos,ray.getDirection(),s)){
                    if(name.equals("parchtear")){
                        BlockPos root=ray.getBlockPos();int radius=p.isShiftKeyDown()?0:1;
                        for(BlockPos at:BlockPos.betweenClosed(root.offset(-radius,-radius,-radius),root.offset(radius,radius,radius))){
                            if(level.hasChunkAt(at)&&!level.getFluidState(at).isEmpty()&&level.mayInteract(p,at)){
                                var state=level.getBlockState(at);
                                if(state.getBlock() instanceof LiquidBlock){level.setBlockAndUpdate(at,AA.block("fake_air").defaultBlockState());level.scheduleTick(at,AA.block("fake_air"),200);spent++;}
                                else if(state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)&&state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)){level.setBlockAndUpdate(at,state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED,false));spent++;}
                            }
                        }
                    }else if(name.equals("stormway")&&level.canSeeSky(pos)){
                        GemRules.lightning(level,pos,p);spent=1;
                    }else if(level.getBlockState(pos).canBeReplaced()){
                        Block result=name.equals("rivertear")?Blocks.WATER:name.equals("mountaintear")?Blocks.LAVA:Blocks.FIRE;
                        if(result!=Blocks.WATER||!(level.dimension()==Level.NETHER)){level.setBlockAndUpdate(pos,result.defaultBlockState());spent=1;}
                    }
                }
            }
        }
        if(spent>0)GemSounds.play(p,name);
        if(!p.getAbilities().instabuild)consume(s,spent);
        return InteractionResult.CONSUME;
    }
    @Override public InteractionResult useOn(UseOnContext ctx){
        if(!Set.of("orderstone","munchstone").contains(name))return InteractionResult.PASS;
        Player p=ctx.getPlayer();if(p==null)return InteractionResult.PASS;
        Level level=ctx.getLevel();BlockPos pos=ctx.getClickedPos();ItemStack s=ctx.getItemInHand();
        if(level.isClientSide())return InteractionResult.SUCCESS;
        if(charge(s)<=0||!level.mayInteract(p,pos))return InteractionResult.FAIL;
        int spent;
        if(name.equals("munchstone")){
            var state=level.getBlockState(pos);int hunger=MunchstoneFood.value(state);
            if(hunger==0)return InteractionResult.PASS;
            var food=p.getFoodData();int hungerMod=hunger;float saturationMod=1;
            if(food.getFoodLevel()+hunger+hungerMod>20)hungerMod=Math.max(0,20-food.getFoodLevel()-hunger);
            if(food.getSaturationLevel()+1+saturationMod>20)saturationMod=Math.max(0,20-food.getSaturationLevel()-1);
            spent=hungerMod+(int)saturationMod;
            if(spent<=0)return InteractionResult.SUCCESS;
            level.removeBlock(pos,false);food.eat(hunger,1);GemSounds.play(p,name);
        }else{
            var state=level.getBlockState(pos);var change=ArchiveData.change(state);if(change==null)return InteractionResult.PASS;
            var next=ArchiveData.apply(change,state);if(next==state)return InteractionResult.PASS;
            spent=change.cost();
            level.setBlockAndUpdate(pos,next);
        }
        if(!p.getAbilities().instabuild)consume(s,spent);return InteractionResult.CONSUME;
    }
}
