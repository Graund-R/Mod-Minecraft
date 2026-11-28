package pocketmod;

import java.util.*;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.attributes.*;
import net.minecraft.entity.passive.*;
import net.minecraft.entity.monster.*;
import net.minecraft.entity.player.*;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.init.*;
import net.minecraft.item.*;
import net.minecraft.nbt.*;
import net.minecraft.network.datasync.*;
import net.minecraft.potion.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;

/** Actual carriers, unique UUIDs, serialization, chains and rollback; no client/server is started. */
public final class PossessionSmoke {
    static class Join extends EntityJoinWorldEvent {Join(Entity e,World w){super(e,w);}@Override public boolean isCancelable(){return true;}}
    static class Death extends LivingDeathEvent {Death(EntityLivingBase e,DamageSource d){super(e,d);}@Override public boolean isCancelable(){return true;}}
    static int checks;
    static void check(boolean c,String n){checks++;if(!c)throw new AssertionError(n);}
    static void near(double a,double b,String n){check(Math.abs(a-b)<.001,n+" "+a+" != "+b);}
    static class Player extends MorphDuplicateSmoke.Player {
        @Override protected void onNewPotionEffect(PotionEffect p){}
        @Override protected void onChangedPotionEffect(PotionEffect p,boolean b){}
        @Override protected void onFinishedPotionEffect(PotionEffect p){}
        @Override public boolean canEntityBeSeen(Entity e){return true;}
    }
    @SuppressWarnings("unchecked") static Player player(TemporalBranchesSmoke.WorldFixture w)throws Exception {
        Player p=MorphDuplicateSmoke.player(w,Player.class);BloodthirstSmoke.field(p,EntityPlayerMP.class,"interactionManager",new PlayerInteractionManager(w));
        java.lang.reflect.Field f=EntityPlayer.class.getDeclaredField("ABSORPTION");f.setAccessible(true);p.getDataManager().register((DataParameter<Float>)f.get(null),0f);java.lang.reflect.Field air=Entity.class.getDeclaredField("AIR");air.setAccessible(true);p.getDataManager().register((DataParameter<Integer>)air.get(null),300);
        return p;
    }
    static <T extends EntityLiving> T at(T mob,World w,double x){mob.setPosition(x,65,8);w.loadedEntityList.add(mob);return mob;}
    public static void main(String[] args)throws Exception {
        TrialPlacementSmoke.main(args);TemporalBranchesSmoke.WorldFixture w=TemporalBranchesSmoke.world();BloodthirstSmoke.field(w,World.class,"worldBorder",new net.minecraft.world.border.WorldBorder());BloodthirstSmoke.field(w.providerFixture,net.minecraft.world.gen.ChunkProviderServer.class,"id2ChunkMap",new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<net.minecraft.world.chunk.Chunk>());
        Player p=player(w);EntityCow cow=at(new EntityCow(w),w,10);UUID cowId=cow.getUniqueID();cow.setHealth(4);ItemStack original=new ItemStack(Items.DIAMOND,7);p.inventory.mainInventory.set(0,original);p.setHealth(13);Mana.set(p,20000);
        check(!PossessionSystem.enter(p,cow),"locked ability cannot capture");AbilityStorage.setLevel(p,AbilityType.MORPHISM,1);AbilityStorage.setLevel(p,AbilityType.POSSESSION,1);double fee=PossessionSystem.price(p,cow),mana=Mana.get(p);
        check(PossessionSystem.enter(p,cow),"capture living wounded cow");check(PossessionSystem.active(p)&&MorphIntegration.isMorphed(p),"borrowed body enters unified gates");near(p.getMaxHealth(),10,"actual carrier maximum health");near(p.getHealth(),4,"actual carrier health without healing");near(Mana.get(p),mana-fee,"one transfer payment");check(!w.loadedEntityList.contains(cow),"original carrier removed without killing");check(PossessionLedger.get(w).reserved(cowId),"UUID exclusively reserved");check(p.inventory.mainInventory.get(0)==original&&original.getCount()==7,"same player inventory survives transfer");
        check(NativeMorph.current(p).type().equals("minecraft:cow"),"unified body model is carrier");check(!NativeMorph.transform(p,NativeForm.capture(new EntityBat(w)).key()),"ordinary morph forbidden in carrier");
        check(w.loadedEntityList.stream().anyMatch(e->e instanceof EntityPossessionEcho),"inert appearance left behind");EntityPossessionEcho echo=(EntityPossessionEcho)w.loadedEntityList.stream().filter(e->e instanceof EntityPossessionEcho).findFirst().get();check(!echo.canBeCollidedWith()&&!echo.writeToNBTOptional(new NBTTagCompound()),"echo has no collision or persistent inventory");check(echo.isInRangeToRenderDist(64*64),"inert tiny hitbox does not hide distant echo");
        p.setHealth(2);EntityCow next=at(new EntityCow(w),w,12);next.setHealth(3);w.rejectSpawn=true;double beforeRollback=Mana.get(p);check(!PossessionSystem.enter(p,next),"release veto aborts chain");near(Mana.get(p),beforeRollback,"release veto refunds payment");check(PossessionSystem.active(p)&&w.loadedEntityList.contains(next)&&PossessionLedger.get(w).reserved(cowId),"failed chain leaves source and target intact");w.rejectSpawn=false;check(PossessionSystem.enter(p,next),"chain into another wounded carrier");near(p.getHealth(),3,"next body has its own wounds");EntityLivingBase released=(EntityLivingBase)w.getEntityFromUuid(cowId);check(released!=null&&released!=cow,"prior actual carrier re-created once");near(released.getHealth(),2,"released carrier preserves received damage");check(released.getUniqueID().equals(cowId),"released UUID unchanged");
        check(PossessionSystem.leave(p),"manual exit");near(p.getHealth(),13,"original health restored without carrier healing");near(p.getMaxHealth(),20,"original body stats restored");check(!PossessionSystem.active(p),"active state cleared");check(p.inventory.mainInventory.get(0)==original,"inventory not duplicated on exit");check(w.getEntityFromUuid(next.getUniqueID())!=null,"second carrier released");
        EntityZombie zombie=at(new EntityZombie(w),w,p.posX+1);check(!PossessionSystem.enter(p,zombie),"hostile requires branch");AbilityStorage.setLevel(p,AbilityType.POSSESSION_HOSTILE,1);zombie.setItemStackToSlot(EntityEquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));zombie.setHealth(6);zombie.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS,100,1));check(PossessionSystem.enter(p,zombie),"hostile branch permits capture");near(p.getHealth(),6,"hostile wounds exact");check(p.isPotionActive(MobEffects.SLOWNESS),"carrier potion copied with duration");check(PossessionSystem.armor(p).get(2).getItem()==Items.IRON_CHESTPLATE,"actual carrier armor separate from inventory");check(p.inventory.armorInventory.get(2).isEmpty(),"carrier gear never enters player armor slots");
        PossessionSystem.damageArmor(p,12);check(PossessionSystem.armor(p).get(2).getItemDamage()==3,"carrier armor receives wear");PossessionSystem.snapshot(p,PossessionSystem.state(p));NBTTagCompound saved=PossessionLedger.get(w).writeToNBT(new NBTTagCompound());PossessionLedger restored=new PossessionLedger();restored.readFromNBT(saved);check(restored.reserved(zombie.getUniqueID()),"world ledger persists exclusive carrier");check(restored.held(p.getUniqueID())!=null,"world ledger restores owner association");
        NBTTagCompound pending=PossessionSystem.state(p).copy();pending.setString("status","release_pending");pending.setDouble("x",p.posX);pending.setDouble("y",p.posY);pending.setDouble("z",p.posZ);PossessionLedger.get(w).put(pending);check(PossessionSystem.spawnRelease(w,pending),"interrupted release can recover");int count=w.loadedEntityList.size();check(PossessionSystem.spawnRelease(w,pending)&&w.loadedEntityList.size()==count,"release recovery is idempotent");
        EntityZombie stale=new EntityZombie(w);stale.setUniqueId(zombie.getUniqueID());EntityJoinWorldEvent join=new Join(stale,w);new PossessionSystem().join(join);check(join.isCanceled(),"stale chunk copy rejected after release");
        PossessionSystem.restore(p,PossessionSystem.state(p),true);
        EntityCow doomed=at(new EntityCow(w),w,p.posX+1);check(PossessionSystem.enter(p,doomed),"capture for death check");AbilityStorage.setLevel(p,AbilityType.POSSESSION_SURVIVAL,1);p.setHealth(0);LivingDeathEvent death=new Death(p,DamageSource.GENERIC);new PossessionSystem().death(death);check(death.isCanceled()&&!PossessionSystem.active(p),"survival branch intercepts carrier death");near(p.getHealth(),13,"survival restores original saved health");check(w.getEntityFromUuid(doomed.getUniqueID())==null,"dead carrier not spawned");EntityCow staleDead=new EntityCow(w);staleDead.setUniqueId(doomed.getUniqueID());EntityJoinWorldEvent staleDeath=new Join(staleDead,w);new PossessionSystem().join(staleDeath);check(staleDeath.isCanceled(),"dead carrier cannot return from stale chunk");
        check(PossessionSystem.allowedMagic(NetAction.TOGGLE_SPECTOR)&&PossessionSystem.allowedMagic(NetAction.TOGGLE_THERMAL)&&PossessionSystem.allowedMagic(NetAction.OPEN_WAREHOUSE),"documented magic exceptions allowed");check(!PossessionSystem.allowedMagic(NetAction.TELEPORT_LOOK)&&!PossessionSystem.allowedMagic(NetAction.DASH)&&!PossessionSystem.allowedMagic(NetAction.START_FLIGHT),"other magic denied");
        EntityCow far=at(new EntityCow(w),w,200);double before=Mana.get(p);check(!PossessionSystem.enter(p,far),"range enforced by server");near(Mana.get(p),before,"failed transfer is free");
        EntityIronGolem strong=at(new EntityIronGolem(w),w,p.posX+1);check(!PossessionSystem.enter(p,strong),"strong carrier gated");AbilityStorage.setLevel(p,AbilityType.POSSESSION_GREATER,1);NativeForm strongForm=NativeForm.capture(strong);NativeMorph.collect(p,strongForm);check(!PossessionSystem.enter(p,strong),"first victory insufficient for strong carrier");NativeMorph.collect(p,strongForm);check(PossessionSystem.enter(p,strong),"two victories and greater branch allow strong body");check(PossessionSystem.leave(p),"leave strong carrier");
        EntityCow reconnect=at(new EntityCow(w),w,p.posX+1);reconnect.setHealth(3);check(PossessionSystem.enter(p,reconnect),"capture for reconnect");p.setHealth(1);PossessionSystem.snapshot(p,PossessionSystem.state(p));new PossessionSystem().logout(new net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent(p));
        Player after=player(w);PlayerData.replace(after,PlayerData.root(p).copy());new PossessionSystem().login(new net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent(after));check(PossessionSystem.active(after)&&NativeMorph.current(after).type().equals("minecraft:cow"),"reconnect restores borrowed body");near(after.getHealth(),1,"reconnect preserves carrier wounds");check(PossessionSystem.leave(after),"restored carrier can be released");p=after;Mana.set(p,20000);
        EntityZombie gear=at(new EntityZombie(w),w,p.posX+1);gear.setItemStackToSlot(EntityEquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));check(PossessionSystem.enter(p,gear),"capture for gear release");PossessionSystem.damageArmor(p,8);check(PossessionSystem.leave(p),"release worn gear");EntityLivingBase releasedGear=(EntityLivingBase)w.getEntityFromUuid(gear.getUniqueID());check(releasedGear.getItemStackFromSlot(EntityEquipmentSlot.CHEST).getItemDamage()==2,"released carrier keeps actual armor wear");
        NativeForm bat=NativeForm.capture(new EntityBat(w));NativeMorph.collect(p,bat);check(NativeMorph.transform(p,bat.key()),"morph before possession");p.setHealth(3);EntityCow fromBat=at(new EntityCow(w),w,p.posX+1);check(PossessionSystem.enter(p,fromBat),"possession starts in copied form");check(w.loadedEntityList.stream().filter(e->e instanceof EntityPossessionEcho).map(e->((EntityPossessionEcho)e).appearance().getCompoundTag("form").getString("type")).anyMatch(t->t.equals("minecraft:bat")),"departure echo preserves current nonhuman form");check(PossessionSystem.leave(p)&&NativeMorph.current(p).type().equals("minecraft:bat"),"exit restores copied origin form");near(p.getHealth(),3,"copied origin health restored exactly");check(p.capabilities.allowFlying,"origin natural flight restored");NativeMorph.demorph(p);
        NativeForm cowProof=NativeForm.capture(new EntityCow(w));NativeMorph.collect(p,cowProof);PossessionSystem.recordVictory(p,new EntityCow(w));check(PossessionSystem.victories(p,"minecraft:cow")==1,"one victory not counted twice by form and ledger");PossessionSystem.recordVictory(p,new EntityCow(w));check(PossessionSystem.victories(p,"minecraft:cow")==2,"two separate victories recorded");
        EntityCow terminal=at(new EntityCow(w),w,p.posX+1);AbilityStorage.setLevel(p,AbilityType.POSSESSION_SURVIVAL,0);check(PossessionSystem.enter(p,terminal),"capture without survival upgrade");p.setHealth(0);Death finalDeath=new Death(p,DamageSource.GENERIC);new PossessionSystem().death(finalDeath);check(!finalDeath.isCanceled()&&p.getHealth()==0&&!PossessionSystem.active(p),"carrier death remains player death without upgrade");
        System.out.println("PossessionSmoke: "+checks+" wounded-body, chain, inventory, authority, release, death and progression checks passed; no game launched");
    }
}
