package pocketmod;

import java.lang.reflect.*;
import java.util.*;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.attributes.*;
import net.minecraft.entity.passive.*;
import net.minecraft.entity.monster.*;
import net.minecraft.entity.player.*;
import net.minecraft.init.*;
import net.minecraft.nbt.*;
import net.minecraft.network.datasync.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.World;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import pocketmod.temporal.NativeMorphTransformer;

/** Real vanilla bodies and body transitions, with an in-memory world. Never starts Minecraft. */
public final class MorphDuplicateSmoke {
    static int checks;
    static void check(boolean v,String name){checks++;if(!v)throw new AssertionError(name);}
    static void near(double a,double b,String name){check(Math.abs(a-b)<.001,name+" "+a+" != "+b);}
    static class Player extends BloodthirstSmoke.Player {
        @Override public void sendPlayerAbilities(){}
        @Override public UUID getUniqueID(){return new UUID(0,17);}
        @Override public boolean isSneaking(){return false;}
        @Override public boolean isPlayerSleeping(){return false;}
    }
    @SuppressWarnings("unchecked")
    static Player player(World w)throws Exception {return player(w,Player.class);}
    static <T extends Player> T player(World w,Class<T> type)throws Exception {
        T p=(T)TrialPlacementSmoke.unsafe.allocateInstance(type);p.world=w;p.data=new NBTTagCompound();p.attributes=new AttributeMap();p.capabilities=new PlayerCapabilities();
        p.attributes.registerAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20);p.attributes.registerAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.1);p.attributes.registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(1);p.attributes.registerAttribute(SharedMonsterAttributes.ARMOR);p.attributes.registerAttribute(SharedMonsterAttributes.ARMOR_TOUGHNESS);
        EntityDataManager dm=new EntityDataManager(p);BloodthirstSmoke.field(p,Entity.class,"dataManager",dm);
        for(Object[] field:new Object[][]{{EntityLivingBase.class,"HEALTH",20f},{Entity.class,"FLAGS",(byte)0}}){Field f=((Class<?>)field[0]).getDeclaredField((String)field[1]);f.setAccessible(true);dm.register((DataParameter<Object>)f.get(null),field[2]);}
        BloodthirstSmoke.field(p,Entity.class,"rand",new Random(7));BloodthirstSmoke.field(p,EntityLivingBase.class,"activePotionsMap",new HashMap<>());
        p.inventory=new InventoryPlayer(p);p.setPosition(8,65,8);return p;
    }
    static byte[] fixture(String method){ClassWriter w=new ClassWriter(0);w.visit(52,Opcodes.ACC_PUBLIC,"net/minecraft/entity/player/EntityPlayer",null,"java/lang/Object",null);MethodVisitor m=w.visitMethod(Opcodes.ACC_PUBLIC,method,"()V",null,null);m.visitCode();m.visitInsn(Opcodes.RETURN);m.visitMaxs(0,1);m.visitEnd();w.visitEnd();return w.toByteArray();}
    static void transformer()throws Exception {
        NativeMorphTransformer t=new NativeMorphTransformer();String target="net.minecraft.entity.player.EntityPlayer";
        for(String name:Arrays.asList("updateSize","func_184808_cD")){byte[] original=fixture(name),patched=t.transform(target,target,original);ClassNode c=new ClassNode();new ClassReader(patched).accept(c,0);int hooks=0;for(MethodNode m:c.methods)for(AbstractInsnNode i:m.instructions.toArray())if(i instanceof MethodInsnNode&&((MethodInsnNode)i).name.equals("keepDimensions"))hooks++;check(hooks==1,"one size guard in "+name);check(Arrays.equals(patched,t.transform(target,target,patched)),"size transform idempotent");}
        check(Arrays.equals(fixture("tick"),t.transform("other","other",fixture("tick"))),"other classes unchanged");
    }
    public static void main(String[] args)throws Exception {
        TrialPlacementSmoke.main(args);TemporalBranchesSmoke.WorldFixture w=TemporalBranchesSmoke.world();BloodthirstSmoke.field(w,World.class,"worldBorder",new net.minecraft.world.border.WorldBorder());BloodthirstSmoke.field(w.providerFixture,net.minecraft.world.gen.ChunkProviderServer.class,"id2ChunkMap",new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<net.minecraft.world.chunk.Chunk>());Player p=player(w);
        EntityCow cow=new EntityCow(w);cow.setPosition(8,65,8);cow.setHealth(1);NativeForm f=NativeForm.capture(cow);
        check(f!=null&&f.type().equals("minecraft:cow"),"real vanilla entity captured");check(MorphIntegration.isAvailable(),"native available without external mods");
        check(!NativeMorph.collect(p,f),"locked ability blocks acquisition");PocketConfig.morphEnabled=true;AbilityStorage.setLevel(p,AbilityType.MORPHISM,1);
        check(NativeMorph.collect(p,f),"first kill acquires");cow.setPosition(10,65,8);cow.setHealth(8);check(!NativeMorph.collect(p,NativeForm.capture(cow)),"position health UUID do not duplicate");check(NativeMorph.forms(p).size()==1,"one permanent form");
        cow.setGrowingAge(-24000);NativeForm child=NativeForm.capture(cow);check(!child.key().equals(f.key()),"child distinct");check(NativeMorph.collect(p,child),"child obtainable");
        EntitySheep sheep=new EntitySheep(w);sheep.setFleeceColor(net.minecraft.item.EnumDyeColor.RED);NativeForm red=NativeForm.capture(sheep);sheep.setFleeceColor(net.minecraft.item.EnumDyeColor.BLUE);check(!red.key().equals(NativeForm.capture(sheep).key()),"texture variants distinct");
        check(!f.data.getCompoundTag("body").hasUniqueId("UUID")&&!f.data.getCompoundTag("body").hasKey("Pos")&&!f.data.getCompoundTag("body").hasKey("Attributes"),"template excludes identity position attributes");
        int entities=w.loadedEntityList.size();EntityLivingBase model=f.create(w);check(model instanceof EntityCow&&w.loadedEntityList.size()==entities,"preview clone never spawned");near(model.getHealth(),model.getMaxHealth(),"dead acquisition makes live preview");
        NBTTagCompound persisted=PlayerData.root(p).copy();Player q=player(w);PlayerData.replace(q,persisted);check(NativeMorph.forms(q).size()==2,"catalogue survives persisted NBT round trip");
        check(!NativeMorph.catalogue(p).getTagList("forms",10).getCompoundTagAt(0).hasKey("body"),"ordinary catalogue sync omits templates");
        PocketConfig.morphCost=10;Mana.set(p,100);p.setHealth(10);
        check(NativeMorph.transform(p,f.key()),"real native transform succeeds");near(Mana.get(p),90,"one mana payment");near(p.getMaxHealth(),10,"cow maximum health");near(p.getHealth(),5,"health fraction preserved");near(p.width,f.data.getFloat("width"),"body hitbox width");check(NativeMorph.keepDimensions(p),"vanilla size guard keeps body");
        check(!NativeMorph.transform(p,"forged-id"),"unowned form rejected");near(Mana.get(p),90,"rejected form costs nothing");
        NativeMorph.demorph(p);near(p.getMaxHealth(),20,"human max health restored");near(p.getHealth(),10,"return does not heal");near(p.width,.6,"human hitbox restored");check(!MorphIntegration.isMorphed(p),"active state cleared");check(!p.capabilities.allowFlying,"human flight unchanged");
        NativeMorph.action(p,3,f.key());check(NativeMorph.find(p,f.key()).data.getBoolean("favorite"),"favorite persisted");NativeMorph.action(p,2,f.key());check(NativeMorph.find(p,f.key())==null,"deletion works");check(NativeMorph.collect(p,f),"deleted form obtainable again");
        NativeForm bat=NativeForm.capture(new EntityBat(w));check(NativeMorphPowers.has(bat,"fly")&&NativeMorphPowers.has(bat,"nofall"),"bat natural flight and fall immunity");
        NativeForm spider=NativeForm.capture(new EntitySpider(w));check(NativeMorphPowers.has(spider,"climb"),"spider climbing");NativeForm blaze=NativeForm.capture(new EntityBlaze(w));check(NativeMorphPowers.has(blaze,"fireproof")&&NativeMorphPowers.action(blaze).equals("smallfireball"),"blaze properties and action");
        check(NativeMorph.collect(p,bat)&&NativeMorph.transform(p,bat.key()),"flight body transform");check(p.capabilities.allowFlying,"body grants flight");NativeMorph.demorph(p);check(!p.capabilities.allowFlying,"return revokes body flight");
        NBTTagCompound unknown=f.data.copy();unknown.setString("key","unknown");unknown.setString("type","missingmod:removed_mob");NativeForm missing=new NativeForm(unknown);NativeMorph.collect(p,missing);double mana=Mana.get(p);check(!NativeMorph.transform(p,"unknown"),"removed mod rejected safely");near(Mana.get(p),mana,"missing entity no charge");
        NativeForm skeleton=NativeForm.capture(new EntitySkeleton(w));NativeMorph.collect(p,skeleton);check(NativeMorph.transform(p,skeleton.key()),"skeleton body");
        check(NativeMorph.creature(p)==EnumCreatureAttribute.UNDEAD,"undead body classification for potions and enchantments");
        int before=w.loadedEntityList.size();NativeMorphPowers.activate(p);check(w.loadedEntityList.size()==before+1,"natural action spawns actual projectile");
        check(((net.minecraft.entity.projectile.EntityArrow)w.loadedEntityList.get(before)).shootingEntity==p,"projectile credited to real player");
        check(((net.minecraft.entity.projectile.EntityArrow)w.loadedEntityList.get(before)).pickupStatus==net.minecraft.entity.projectile.EntityArrow.PickupStatus.DISALLOWED,"natural arrow cannot duplicate items");
        NativeMorphPowers.activate(p);check(w.loadedEntityList.size()==before+1,"server rejects action during cooldown");NativeMorph.demorph(p);check(NativeMorph.transform(p,skeleton.key()),"return to recently used body");NativeMorphPowers.activate(p);check(w.loadedEntityList.size()==before+1,"switching cannot reset cooldown");
        NativeMorph.demorph(p);Mana.set(p,0);check(!NativeMorph.transform(p,bat.key()),"insufficient mana rejects transform");check(!MorphIntegration.isMorphed(p),"failed payment keeps human state");
        io.netty.buffer.ByteBuf wire=io.netty.buffer.Unpooled.buffer();NativeMorphMessage packet=new NativeMorphMessage(p.getUniqueID(),NativeMorph.catalogue(p),"catalog");packet.toBytes(wire);NativeMorphMessage received=new NativeMorphMessage();received.fromBytes(wire);check(received.player.equals(p.getUniqueID())&&received.kind.equals("catalog")&&received.data.equals(NativeMorph.catalogue(p)),"owner collection packet roundtrip");wire.release();
        transformer();System.out.println("Native morph: "+checks+" checks passed; no game launched");
    }
}
