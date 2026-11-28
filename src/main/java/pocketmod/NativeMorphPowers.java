package pocketmod;

import java.util.*;
import net.minecraft.entity.*;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.player.*;
import net.minecraft.entity.projectile.*;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.init.*;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.nbt.NBTTagCompound;

/** Natural properties and server-only attacks. Mods can register their own adapter by entity ID. */
public final class NativeMorphPowers {
    public interface Adapter {
        Set<String> passives(NativeForm form);
        String action(NativeForm form);
        int cooldown(NativeForm form);
        boolean activate(EntityPlayerMP player,NativeForm form);
        default void tick(EntityPlayerMP player,NativeForm form){}
        default void melee(NativeForm form,EntityLivingBase victim){}
    }
    private static final Map<String,Adapter> ADAPTERS=new HashMap<>();
    public static void register(String entityId,Adapter adapter){Objects.requireNonNull(adapter);ADAPTERS.put(entityId,adapter);}
    private static boolean one(NativeForm f,String... names){for(String n:names)if(f.type().equals("minecraft:"+n))return true;return false;}
    public static Set<String> passives(NativeForm f){
        LinkedHashSet<String> a=new LinkedHashSet<>();
        if(f.data.getBoolean("fireproof")||one(f,"blaze","ghast","magma_cube","wither_skeleton","zombie_pigman","wither"))a.add("fireproof");
        if(f.data.getBoolean("waterbreath")||one(f,"squid","guardian","elder_guardian"))a.add("waterbreath");
        if(f.data.getBoolean("flies")||one(f,"bat","parrot","blaze","ghast","vex","wither","ender_dragon"))a.add("fly");
        if(a.contains("fly")||one(f,"chicken","rabbit","horse","donkey","mule","skeleton_horse","zombie_horse","villager_golem","snowman"))a.add("nofall");
        if(one(f,"chicken"))a.add("glide");
        if(one(f,"spider","cave_spider"))a.add("climb");
        if(one(f,"horse","donkey","mule","skeleton_horse","zombie_horse","villager_golem"))a.add("step");
        if(one(f,"squid","guardian","elder_guardian")){a.add("swim");a.add("nightvision");}
        if(one(f,"bat"))a.add("nightvision");
        if(one(f,"enderman","blaze","snowman"))a.add("waterallergy");
        if(one(f,"zombie","zombie_villager","skeleton","stray"))a.add("sunburn");
        if(f.data.getBoolean("undead"))a.add("undead");
        if(one(f,"zombie","zombie_villager","zombie_pigman","husk"))a.add("hungerless");
        if(one(f,"rabbit","slime","magma_cube","guardian","elder_guardian"))a.add("jump");
        if(one(f,"snowman"))a.add("snowtrail");
        Adapter adapter=ADAPTERS.get(f.type());if(adapter!=null)a.addAll(adapter.passives(f));return a;
    }
    public static boolean has(NativeForm f,String passive){return f!=null&&passives(f).contains(passive);}
    public static String action(NativeForm f){
        if(f==null)return "";Adapter a=ADAPTERS.get(f.type());if(a!=null)return a.action(f);
        if(one(f,"skeleton","stray"))return "arrow";
        if(one(f,"blaze"))return "smallfireball";
        if(one(f,"ghast"))return "fireball";
        if(one(f,"wither"))return "skull";
        if(one(f,"ender_dragon"))return "dragonbreath";
        if(one(f,"enderman"))return "teleport";
        if(one(f,"shulker"))return "bullet";
        if(one(f,"endermite"))return "randomteleport";
        if(one(f,"creeper"))return "explode";
        if(one(f,"snowman"))return "snowball";
        if(one(f,"llama"))return "spit";
        if(one(f,"witch"))return "potion";
        if(one(f,"horse","donkey","mule","skeleton_horse","zombie_horse","rabbit","slime","magma_cube"))return "jump";
        if(one(f,"guardian","elder_guardian"))return "beam";
        return "";
    }
    public static int cooldown(NativeForm f){Adapter a=ADAPTERS.get(f.type());if(a!=null)return Math.max(1,a.cooldown(f));String s=action(f);return s.equals("teleport")?60:s.equals("explode")?100:s.equals("jump")?20:40;}
    public static void configure(EntityPlayer p,NativeForm f){
        if(p.isCreative()||p.isSpectator())return;
        boolean fly=has(f,"fly")||NativeMorph.state(p).getBoolean("allowFlying");
        boolean changed=p.capabilities.allowFlying!=fly;p.capabilities.allowFlying=fly;
        if(!fly)p.capabilities.isFlying=false;
        p.capabilities.setFlySpeed(has(f,"fly")?.05f:NativeMorph.state(p).getFloat("flySpeed"));
        if(changed&&p instanceof EntityPlayerMP)((EntityPlayerMP)p).sendPlayerAbilities();
    }
    public static void movement(EntityPlayer p,NativeForm f){
        if(has(f,"nofall"))p.fallDistance=0;
        if(has(f,"glide")&&!p.onGround&&p.motionY<-.12)p.motionY=-.12;
        if(has(f,"climb")&&p.collidedHorizontally&&!p.isSneaking()){p.motionY=.2;p.fallDistance=0;if(!p.world.isRemote)p.velocityChanged=true;}
        if(has(f,"swim")&&p.isInWater()){if(p.isSprinting()){Vec3d look=p.getLookVec();p.motionX+=look.x*.035;p.motionY+=look.y*.035;p.motionZ+=look.z*.035;}p.fallDistance=0;}
    }
    public static void tick(EntityPlayerMP p,NativeForm f){
        if(has(f,"undead"))p.removePotionEffect(MobEffects.POISON);
        if(has(f,"waterbreath"))p.setAir(300);
        movement(p,f);
        if(has(f,"nightvision"))p.addPotionEffect(new PotionEffect(MobEffects.NIGHT_VISION,220,0,true,false));
        if(has(f,"jump"))p.addPotionEffect(new PotionEffect(MobEffects.JUMP_BOOST,5,1,true,false));
        if(has(f,"hungerless")&&p.getFoodStats().getFoodLevel()<20)p.getFoodStats().addStats(1,0);
        if(p.ticksExisted%20==0){
            if(has(f,"waterallergy")&&p.isWet())p.attackEntityFrom(DamageSource.DROWN,1);
            if(has(f,"sunburn")&&p.world.isDaytime()&&!p.isWet()&&p.getItemStackFromSlot(EntityEquipmentSlot.HEAD).isEmpty()&&p.world.canSeeSky(p.getPosition())&&p.getBrightness()>.5)p.setFire(4);
            if(has(f,"snowtrail")&&p.world.getGameRules().getBoolean("mobGriefing")){BlockPos pos=p.getPosition();if(p.world.getBiome(pos).getTemperature(pos)<.8f&&p.world.isAirBlock(pos)&&Blocks.SNOW_LAYER.canPlaceBlockAt(p.world,pos)&&p.canPlayerEdit(pos,EnumFacing.UP,ItemStack.EMPTY))p.world.setBlockState(pos,Blocks.SNOW_LAYER.getDefaultState(),3);}
        }
        Adapter a=ADAPTERS.get(f.type());if(a!=null)a.tick(p,f);
    }
    public static void melee(NativeForm f,EntityLivingBase victim){
        if(one(f,"cave_spider"))victim.addPotionEffect(new PotionEffect(MobEffects.POISON,100,0));
        if(one(f,"wither_skeleton","wither"))victim.addPotionEffect(new PotionEffect(MobEffects.WITHER,100,0));
        if(one(f,"husk"))victim.addPotionEffect(new PotionEffect(MobEffects.HUNGER,140,0));
        if(one(f,"villager_golem")){victim.motionY+=.4;victim.velocityChanged=true;}
        Adapter a=ADAPTERS.get(f.type());if(a!=null)a.melee(f,victim);
    }
    public static void activate(EntityPlayerMP p){
        NativeForm f=NativeMorph.current(p);if(f==null||!p.isEntityAlive()||!PocketConfig.morphEnabled||!AbilityStorage.isUnlocked(p,AbilityType.MORPHISM))return;
        String name=action(f);if(name.isEmpty())return;NBTTagCompound s=NativeMorph.state(p);long now=p.world.getTotalWorldTime();
        if(now<s.getLong("cooldown"))return;
        if(name.equals("explode")&&!p.isSneaking()){NativeMorph.say(p,"sneak_explode");return;}
        Adapter adapter=ADAPTERS.get(f.type());
        boolean success=adapter!=null?adapter.activate(p,f):vanilla(p,f,name);
        if(success){s.setLong("cooldown",now+cooldown(f));
            net.minecraft.nbt.NBTTagList forms=s.getTagList("forms",10);for(int i=0;i<forms.tagCount();i++){NBTTagCompound n=forms.getCompoundTagAt(i);if(n.getString("key").equals(f.key()))n.setLong("cooldown",now+cooldown(f));}
            NativeMorph.publish(p);}
    }
    private static boolean vanilla(EntityPlayerMP p,NativeForm f,String name){
        Vec3d look=p.getLookVec();Vec3d origin=p.getPositionEyes(1).add(look.scale(p.width/2+.35));
        if(name.equals("randomteleport")){for(int i=0;i<16;i++){double x=p.posX+(p.getRNG().nextDouble()-.5)*32,y=p.posY+p.getRNG().nextInt(17)-8,z=p.posZ+(p.getRNG().nextDouble()-.5)*32;if(p.world.isBlockLoaded(new BlockPos(x,y,z))&&p.attemptTeleport(x,y,z)){p.connection.setPlayerLocation(p.posX,p.posY,p.posZ,p.rotationYaw,p.rotationPitch);return true;}}return false;}
        if(name.equals("jump")){if(!p.onGround)return false;p.motionY=.8;p.velocityChanged=true;return true;}
        if(name.equals("teleport")){
            Vec3d hit=p.world.rayTraceBlocks(p.getPositionEyes(1),p.getPositionEyes(1).add(look.scale(24)),false,true,false)==null?origin.add(look.scale(20)):p.world.rayTraceBlocks(p.getPositionEyes(1),p.getPositionEyes(1).add(look.scale(24)),false,true,false).hitVec.subtract(look.scale(p.width/2+.5));
            for(int i=0;i<24;i++){Vec3d at=hit.subtract(look.scale(i));AxisAlignedBB bb=new AxisAlignedBB(at.x-p.width/2,at.y,at.z-p.width/2,at.x+p.width/2,at.y+p.height,at.z+p.width/2);if(p.world.isBlockLoaded(new BlockPos(at))&&p.world.getWorldBorder().contains(bb)&&p.world.getCollisionBoxes(p,bb).isEmpty()&&!p.world.containsAnyLiquid(bb)){p.connection.setPlayerLocation(at.x,at.y,at.z,p.rotationYaw,p.rotationPitch);p.fallDistance=0;p.world.playSound(null,at.x,at.y,at.z,SoundEvents.ENTITY_ENDERMEN_TELEPORT,SoundCategory.PLAYERS,1,1);return true;}}return false;
        }
        if(name.equals("explode")){if(!p.world.getGameRules().getBoolean("mobGriefing"))p.world.createExplosion(p,p.posX,p.posY,p.posZ,3,false);else p.world.createExplosion(p,p.posX,p.posY,p.posZ,3,true);p.attackEntityFrom(DamageSource.causePlayerDamage(p).setDamageBypassesArmor(),1000);return true;}
        if(name.equals("beam")||name.equals("bullet")){
            RayTraceResult wall=p.world.rayTraceBlocks(p.getPositionEyes(1),origin.add(look.scale(16)),false,true,false);double range=wall==null?16:p.getPositionEyes(1).distanceTo(wall.hitVec);EntityLivingBase target=null;double best=range;
            for(EntityLivingBase e:p.world.getEntitiesWithinAABB(EntityLivingBase.class,p.getEntityBoundingBox().expand(look.x*16,look.y*16,look.z*16).grow(1))){if(e==p||!e.isEntityAlive())continue;RayTraceResult ray=e.getEntityBoundingBox().grow(.2).calculateIntercept(p.getPositionEyes(1),p.getPositionEyes(1).add(look.scale(range)));if(ray!=null){double dist=p.getPositionEyes(1).distanceTo(ray.hitVec);if(dist<best){best=dist;target=e;}}}
            if(target==null)return false;
            if(name.equals("bullet")){EntityShulkerBullet bullet=new EntityShulkerBullet(p.world,p,target,EnumFacing.Axis.Y);bullet.setPosition(origin.x,origin.y,origin.z);return p.world.spawnEntity(bullet);}
            target.attackEntityFrom(DamageSource.causeIndirectMagicDamage(p,p),6);p.getServerWorld().spawnParticle(EnumParticleTypes.WATER_BUBBLE,target.posX,target.posY+target.height*.5,target.posZ,12,.3,.3,.3,.02);return true;
        }
        Entity projectile;
        if(name.equals("arrow")){EntityTippedArrow arrow=new EntityTippedArrow(p.world,p);arrow.shoot(p,p.rotationPitch,p.rotationYaw,0,2.2f,1);arrow.pickupStatus=EntityArrow.PickupStatus.DISALLOWED;if(one(f,"stray"))arrow.addEffect(new PotionEffect(MobEffects.SLOWNESS,200,0));projectile=arrow;}
        else if(name.equals("snowball")){EntitySnowball snow=new EntitySnowball(p.world,p);snow.shoot(p,p.rotationPitch,p.rotationYaw,0,1.5f,1);projectile=snow;}
        else if(name.equals("potion")){ItemStack stack=PotionUtils.addPotionToItemStack(new ItemStack(Items.SPLASH_POTION),PotionTypes.POISON);EntityPotion potion=new EntityPotion(p.world,p,stack);potion.shoot(p,p.rotationPitch,p.rotationYaw,0,.8f,1);projectile=potion;}
        else if(name.equals("smallfireball")){projectile=new EntitySmallFireball(p.world,p,look.x,look.y,look.z);}
        else if(name.equals("fireball")){EntityLargeFireball ball=new EntityLargeFireball(p.world,p,look.x,look.y,look.z);ball.explosionPower=1;projectile=ball;}
        else if(name.equals("skull"))projectile=new EntityWitherSkull(p.world,p,look.x,look.y,look.z);
        else if(name.equals("dragonbreath"))projectile=new EntityDragonFireball(p.world,p,look.x,look.y,look.z);
        else if(name.equals("spit")){EntityLlamaSpit spit=new EntityLlamaSpit(p.world);spit.shoot(look.x,look.y,look.z,1.8f,.5f);spit.getEntityData().setUniqueId("pocket_morph_owner",p.getUniqueID());projectile=spit;}
        else return false;
        projectile.setPosition(origin.x,origin.y,origin.z);return p.world.spawnEntity(projectile);
    }
    private NativeMorphPowers(){}
}
