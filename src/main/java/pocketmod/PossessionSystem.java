package pocketmod;

import java.util.*;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.attributes.*;
import net.minecraft.entity.passive.*;
import net.minecraft.entity.monster.*;
import net.minecraft.entity.player.*;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.*;
import net.minecraft.nbt.*;
import net.minecraft.potion.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.*;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.*;

/** Possession borrows one actual carrier. Its serialized body cannot act, loot, or exist twice. */
public final class PossessionSystem {
    private static final String KEY="possession";
    private static final java.lang.reflect.Field FIRE=fireField();
    private static java.lang.reflect.Field fireField(){for(String name:new String[]{"fire","field_190534_ay"})try{java.lang.reflect.Field field=Entity.class.getDeclaredField(name);field.setAccessible(true);return field;}catch(NoSuchFieldException ignored){}throw new IllegalStateException("Entity fire field unavailable");}
    private static int fire(Entity entity){try{return FIRE.getInt(entity);}catch(IllegalAccessException ex){throw new IllegalStateException(ex);}}
    private static void fire(Entity entity,int ticks){try{FIRE.setInt(entity,ticks);}catch(IllegalAccessException ex){throw new IllegalStateException(ex);}}
    private static final IAttribute[] ATTRS={SharedMonsterAttributes.MAX_HEALTH,SharedMonsterAttributes.MOVEMENT_SPEED,SharedMonsterAttributes.ATTACK_DAMAGE,SharedMonsterAttributes.ARMOR,SharedMonsterAttributes.ARMOR_TOUGHNESS};
    private static final String[] STATS={"health","speed","damage","armor","toughness"};
    private static final Map<EntityPlayer,List<ItemStack>> ARMOR=new WeakHashMap<>(),HANDS=new WeakHashMap<>();
    public static boolean branch(AbilityType a){return a.id.startsWith("possession");}
    public static AbilityType parent(AbilityType a){return a==AbilityType.POSSESSION?AbilityType.MORPHISM:a==AbilityType.POSSESSION_GREATER?AbilityType.POSSESSION_HOSTILE:branch(a)?AbilityType.POSSESSION:null;}
    public static boolean active(EntityPlayer p){return p!=null&&"held".equals(state(p).getString("status"));}
    public static NBTTagCompound state(EntityPlayer p){return PlayerData.root(p).getCompoundTag(KEY);}
    public static NativeForm body(EntityPlayer p){NBTTagCompound s=state(p);return "held".equals(s.getString("status"))&&s.hasKey("form",10)?new NativeForm(s.getCompoundTag("form")):null;}
    public static int range(EntityPlayer p){return new int[]{0,8,16,32,64}[Math.min(4,Math.max(0,AbilityStorage.getLevel(p,AbilityType.POSSESSION)))];}
    public static boolean strong(EntityLivingBase e){return !e.isNonBoss()||e.getMaxHealth()>=80||attribute(e,SharedMonsterAttributes.ATTACK_DAMAGE)>=12;}
    private static double attribute(EntityLivingBase e,IAttribute a){IAttributeInstance i=e.getEntityAttribute(a);return i==null?0:i.getAttributeValue();}
    static boolean neutral(EntityLivingBase e){return e instanceof EntitySpider||e instanceof EntityEnderman||e instanceof EntityPigZombie||e instanceof EntityWolf||e instanceof EntityPolarBear||e instanceof EntityIronGolem||e instanceof EntityLlama;}
    static boolean ally(EntityLivingBase e,EntityPlayer p){return e instanceof EntityTameable&&p.getUniqueID().equals(((EntityTameable)e).getOwnerId())||e.getEntityData().hasUniqueId("pocket_minion_owner")&&p.getUniqueID().equals(e.getEntityData().getUniqueId("pocket_minion_owner"));}
    public static int victories(EntityPlayer p,String type){int proof=PlayerData.root(p).getCompoundTag("possession_victories").getInteger(type),count=0;for(NativeForm f:NativeMorph.forms(p))if(type.equals(f.type()))count+=f.data.getInteger("victories");return Math.min(2,Math.max(proof,count));}
    static void recordVictory(EntityPlayer p,EntityLivingBase target){if(ally(target,p)||target.getEntityData().getBoolean("pocket_native_copy"))return;ResourceLocation id=EntityList.getKey(target);if(id==null)return;NBTTagCompound root=PlayerData.root(p);if(!root.hasKey("possession_victories",10))root.setTag("possession_victories",new NBTTagCompound());NBTTagCompound wins=root.getCompoundTag("possession_victories");wins.setInteger(id.toString(),Math.min(2,wins.getInteger(id.toString())+1));}
    public static double price(EntityPlayer p,EntityLivingBase target){
        double danger=15+target.getMaxHealth()*1.5+attribute(target,SharedMonsterAttributes.ATTACK_DAMAGE)*3+attribute(target,SharedMonsterAttributes.ARMOR)*2;
        double factor=ally(target,p)?.25:target instanceof IMob&&!neutral(target)?2:neutral(target)?1.35:1;
        if(strong(target))factor*=4*(.5+.5*target.getHealth()/Math.max(1,target.getMaxHealth()));
        double saving=new double[]{1,.9,.75,.6,.5}[Math.min(4,Math.max(0,AbilityStorage.getLevel(p,AbilityType.POSSESSION_ECONOMY)))];
        return Math.ceil(danger*factor*saving*Mana.getPriceMultiplier(p));
    }
    static String rejection(EntityPlayerMP p,EntityLivingBase e){
        if(!PocketConfig.morphEnabled||!AbilityStorage.isUnlocked(p,AbilityType.MORPHISM)||!AbilityStorage.isUnlocked(p,AbilityType.POSSESSION))return "locked";
        if(e==null||e==p||e instanceof EntityPlayer||e instanceof EntityDecoy||!(e instanceof EntityLiving)||!p.world.loadedEntityList.contains(e)||!e.isEntityAlive()||!p.isEntityAlive()||p.isRiding()||e.isRiding()||e.isBeingRidden()||p.isSpectator()&&!Spector.isActive(p)||TemporalSystem.busy(p))return "invalid";
        if(p.world!=e.world||PocketDimensionManager.isPocketDimension(p.dimension)||p.getDistance(e)>range(p)||!p.world.isBlockLoaded(e.getPosition()))return "range";
        if(!p.canEntityBeSeen(e)&&!Thermal.isOn(p)&&!Spector.isActive(p))return "hidden";
        if(e.getEntityData().getBoolean("pocket_native_copy")||e.getEntityData().getBoolean("pocket_possession_echo")||PossessionLedger.get(p.world).reserved(e.getUniqueID()))return "occupied";
        if(e instanceof EntityTameable&&((EntityTameable)e).getOwnerId()!=null&&!ally(e,p))return "owned";
        if(e instanceof IMob&&!neutral(e)&&!ally(e,p)&&!AbilityStorage.isUnlocked(p,AbilityType.POSSESSION_HOSTILE))return "hostile";
        ResourceLocation id=EntityList.getKey(e);if(id==null)return "invalid";
        if(strong(e)&&(!AbilityStorage.isUnlocked(p,AbilityType.POSSESSION_GREATER)||victories(p,id.toString())<2))return "strong";
        return null;
    }
    public static void action(EntityPlayerMP p,int op,int target){if(op==0){Entity e=p.world.getEntityByID(target);if(e instanceof EntityLivingBase&&aimed(p,(EntityLivingBase)e))enter(p,(EntityLivingBase)e);}else if(op==1)leave(p);}
    static boolean aimed(EntityPlayer p,EntityLivingBase target){Vec3d start=p.getPositionEyes(1),end=start.add(p.getLookVec().scale(range(p)));AxisAlignedBB box=target.getEntityBoundingBox().grow(.2);return box.contains(start)||box.calculateIntercept(start,end)!=null;}
    public static boolean enter(EntityPlayerMP p,EntityLivingBase target){
        String denied=rejection(p,target);if(denied!=null){message(p,denied);return false;}
        NativeForm form=NativeForm.capture(target);if(form==null)return false;baseline(target,form);
        NBTTagCompound raw=new NBTTagCompound();try{target.writeToNBT(raw);raw.setString("id",EntityList.getKey(target).toString());}catch(RuntimeException ex){message(p,"invalid");return false;}
        if(raw.toString().length()>262144){message(p,"invalid");return false;}
        double fee=price(p,target);if(!Mana.spend(p,fee)){message(p,"mana");return false;}
        NBTTagCompound previous=active(p)?state(p):null;
        Vec3d departure=Spector.isActive(p)&&Spector.body(p)!=null?Spector.body(p).getPositionVector():p.getPositionVector();
        NativeForm departing=NativeMorph.current(p);
        NBTTagCompound origin=previous==null?origin(p):previous.getCompoundTag("origin").copy();
        // Releasing a previous carrier can be vetoed by world protection: abort before touching the target.
        if(previous!=null&&!releaseCarrier(p,previous,departure)){Mana.add(p,fee);message(p,"release_failed");return false;}
        NBTTagCompound session=new NBTTagCompound();session.setString("session",UUID.randomUUID().toString());session.setString("carrier",target.getUniqueID().toString());session.setString("owner",p.getUniqueID().toString());session.setString("status","held");session.setInteger("dimension",p.dimension);session.setDouble("x",target.posX);session.setDouble("y",target.posY);session.setDouble("z",target.posZ);session.setTag("carrier_nbt",raw);session.setTag("initial_effects",raw.getTagList("ActiveEffects",10).copy());session.setTag("origin",origin);
        form.data.setDouble("hand_damage",itemBonus(target.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND),EntityEquipmentSlot.MAINHAND,SharedMonsterAttributes.ATTACK_DAMAGE));form.data.setTag("equipment",equipment(target));form.data.setBoolean("possessed",true);session.setTag("form",form.data);session.setFloat("health",target.getHealth());session.setInteger("hurt_resistant",target.hurtResistantTime);session.setLong("cooldown",0);
        PossessionLedger ledger=PossessionLedger.get(p.world);ledger.put(session);p.world.removeEntityDangerously(target);
        if(Spector.isActive(p))Spector.detachForPossession(p);
        else {Flight.stop(p);}
        PlayerData.root(p).setTag(KEY,session);ARMOR.remove(p);HANDS.remove(p);
        p.clearActivePotions();NativeMorph.borrow(p,form);readEffects(p,raw.getTagList("ActiveEffects",10));p.setHealth(session.getFloat("health"));p.setAbsorptionAmount(raw.getFloat("AbsorptionAmount"));fire(p,raw.getShort("Fire"));p.setAir(raw.getShort("Air"));p.hurtResistantTime=session.getInteger("hurt_resistant");p.hurtTime=raw.getShort("HurtTime");
        position(p,target.posX,target.posY,target.posZ,p.rotationYaw,p.rotationPitch);
        if(previous==null)echo(p,departing,origin,departure);
        trail(p,departure,target.getPositionVector());NativeMorph.publish(p);if(p.connection!=null)NetworkHandler.sync(p);return true;
    }
    private static NBTTagCompound origin(EntityPlayer p){
        NBTTagCompound n=new NBTTagCompound();NBTTagCompound nativeState=NativeMorph.state(p).copy();nativeState.removeTag("forms");n.setTag("native",nativeState);n.setFloat("health",p.getHealth());n.setFloat("max_health",p.getMaxHealth());n.setFloat("absorption",p.getAbsorptionAmount());n.setInteger("fire",fire(p));n.setInteger("air",p.getAir());n.setInteger("hurt_resistant",p.hurtResistantTime);n.setTag("effects",effects(p));n.setLong("tick",p.world.getTotalWorldTime());n.setInteger("game_mode",p instanceof EntityPlayerMP?(Spector.isActive(p)?Spector.previousGameType((EntityPlayerMP)p).getID():((EntityPlayerMP)p).interactionManager.getGameType().getID()):0);n.setTag("equipment",equipment(p));return n;
    }
    static NBTTagList equipment(EntityLivingBase e){NBTTagList a=new NBTTagList();for(EntityEquipmentSlot slot:EntityEquipmentSlot.values()){NBTTagCompound n=new NBTTagCompound();n.setInteger("slot",slot.ordinal());e.getItemStackFromSlot(slot).writeToNBT(n);a.appendTag(n);}return a;}
    static NBTTagList effects(EntityLivingBase e){NBTTagList a=new NBTTagList();for(PotionEffect effect:e.getActivePotionEffects())a.appendTag(effect.writeCustomPotionEffectToNBT(new NBTTagCompound()));return a;}
    static void readEffects(EntityLivingBase e,NBTTagList a){for(int i=0;i<a.tagCount();i++){PotionEffect effect=PotionEffect.readCustomPotionEffectFromNBT(a.getCompoundTagAt(i));if(effect!=null)e.addPotionEffect(effect);}}
    private static void position(EntityPlayerMP p,double x,double y,double z,float yaw,float pitch){if(p.connection!=null)p.connection.setPlayerLocation(x,y,z,yaw,pitch);else p.setLocationAndAngles(x,y,z,yaw,pitch);p.fallDistance=0;}
    private static Set<UUID> potionModifiers(EntityLivingBase e,IAttribute attribute){Set<UUID> ids=new HashSet<>();for(PotionEffect effect:e.getActivePotionEffects()){AttributeModifier mod=effect.getPotion().getAttributeModifierMap().get(attribute);if(mod!=null)ids.add(mod.getID());}return ids;}
    static void baseline(EntityLivingBase entity,NativeForm form){
        for(int i=0;i<ATTRS.length;i++){IAttributeInstance original=entity.getEntityAttribute(ATTRS[i]);if(original==null)continue;AttributeMap map=new AttributeMap();IAttributeInstance copy=map.registerAttribute(ATTRS[i]);copy.setBaseValue(original.getBaseValue());Set<UUID> potions=potionModifiers(entity,ATTRS[i]);for(AttributeModifier m:original.getModifiers())if(!potions.contains(m.getID()))copy.applyModifier(m);form.data.setDouble(STATS[i],copy.getAttributeValue());}
    }
    static void refreshStats(EntityPlayer p,NativeForm form){
        NativeForm adjusted=new NativeForm(form.data);boolean changed=false;
        for(int i=0;i<ATTRS.length;i++){AttributeMap map=new AttributeMap();IAttributeInstance expected=map.registerAttribute(ATTRS[i]);double base=form.data.getDouble(STATS[i]);
            if(ATTRS[i]==SharedMonsterAttributes.ATTACK_DAMAGE){ItemStack weapon=p.inventory.getCurrentItem().isEmpty()?hands(p).get(0):p.inventory.getCurrentItem();base+=itemBonus(weapon,EntityEquipmentSlot.MAINHAND,ATTRS[i])-form.data.getDouble("hand_damage");}
            expected.setBaseValue(base);for(PotionEffect effect:p.getActivePotionEffects()){AttributeModifier m=effect.getPotion().getAttributeModifierMap().get(ATTRS[i]);if(m!=null)expected.applyModifier(new AttributeModifier(m.getID(),m.getName(),effect.getPotion().getAttributeModifierAmount(effect.getAmplifier(),m),m.getOperation()));}double value=expected.getAttributeValue();adjusted.data.setDouble(STATS[i],value);IAttributeInstance actual=p.getEntityAttribute(ATTRS[i]);if(actual!=null&&Math.abs(actual.getAttributeValue()-value)>.0001)changed=true;}
        if(changed)NativeMorph.borrowedAttributes(p,adjusted);
    }
    static void refreshClientEquipment(EntityPlayer p){ARMOR.remove(p);HANDS.remove(p);}
    public static List<ItemStack> armor(EntityPlayer p){
        if(!active(p))return null;List<ItemStack> armor=ARMOR.get(p);if(armor==null){armor=new ArrayList<>();NBTTagList n=state(p).getCompoundTag("carrier_nbt").getTagList("ArmorItems",10);for(int i=0;i<4;i++)armor.add(i<n.tagCount()?new ItemStack(n.getCompoundTagAt(i)):clientSlot(p,i+2));ARMOR.put(p,armor);}return armor;
    }
    private static List<ItemStack> hands(EntityPlayer p){List<ItemStack> list=HANDS.get(p);if(list==null){list=new ArrayList<>();NBTTagList n=state(p).getCompoundTag("carrier_nbt").getTagList("HandItems",10);for(int i=0;i<2;i++)list.add(i<n.tagCount()?new ItemStack(n.getCompoundTagAt(i)):clientSlot(p,i));HANDS.put(p,list);}return list;}
    private static ItemStack clientSlot(EntityPlayer p,int ordinal){NBTTagList n=state(p).getCompoundTag("form").getTagList("equipment",10);for(int i=0;i<n.tagCount();i++)if(n.getCompoundTagAt(i).getInteger("slot")==ordinal)return new ItemStack(n.getCompoundTagAt(i));return ItemStack.EMPTY;}
    public static ItemStack slotHook(Object object,Object equipment){
        if(!(object instanceof EntityPlayer)||!(equipment instanceof EntityEquipmentSlot)||!active((EntityPlayer)object))return null;
        EntityPlayer p=(EntityPlayer)object;EntityEquipmentSlot slot=(EntityEquipmentSlot)equipment;
        if(slot.getSlotType()==EntityEquipmentSlot.Type.ARMOR)return armor(p).get(slot.getIndex());
        ItemStack own=slot==EntityEquipmentSlot.MAINHAND?p.inventory.getCurrentItem():p.inventory.offHandInventory.get(0);
        return own.isEmpty()?hands(p).get(slot.getIndex()):null;
    }
    public static boolean damageArmor(Object object,float damage){
        if(!(object instanceof EntityPlayer)||!active((EntityPlayer)object))return false;EntityPlayer p=(EntityPlayer)object;int points=Math.max(1,(int)(damage/4));List<ItemStack> armor=armor(p);double before=armorBonus(armor,SharedMonsterAttributes.ARMOR),tough=armorBonus(armor,SharedMonsterAttributes.ARMOR_TOUGHNESS);
        for(ItemStack stack:armor)if(!stack.isEmpty())stack.damageItem(points,p);
        NBTTagCompound f=state(p).getCompoundTag("form");f.setDouble("armor",Math.max(0,f.getDouble("armor")+armorBonus(armor,SharedMonsterAttributes.ARMOR)-before));f.setDouble("toughness",Math.max(0,f.getDouble("toughness")+armorBonus(armor,SharedMonsterAttributes.ARMOR_TOUGHNESS)-tough));return true;
    }
    private static double itemBonus(ItemStack item,EntityEquipmentSlot slot,IAttribute attribute){double sum=0;for(AttributeModifier modifier:item.getAttributeModifiers(slot).get(attribute.getName()))if(modifier.getOperation()==0)sum+=modifier.getAmount();return sum;}
    private static double armorBonus(List<ItemStack> armor,IAttribute attr){double sum=0;for(int i=0;i<armor.size();i++){EntityEquipmentSlot slot=EntityEquipmentSlot.values()[i+2];for(AttributeModifier mod:armor.get(i).getAttributeModifiers(slot).get(attr.getName()))if(mod.getOperation()==0)sum+=mod.getAmount();}return sum;}
    public static Iterable<ItemStack> armorHook(Object object){return object instanceof EntityPlayer?armor((EntityPlayer)object):null;}
    static void snapshot(EntityPlayerMP p,NBTTagCompound s){
        s.setFloat("health",p.getHealth());s.setLong("cooldown",NativeMorph.state(p).getLong("cooldown"));
        NBTTagCompound raw=s.getCompoundTag("carrier_nbt");NBTTagList motion=new NBTTagList();motion.appendTag(new NBTTagDouble(p.motionX));motion.appendTag(new NBTTagDouble(p.motionY));motion.appendTag(new NBTTagDouble(p.motionZ));raw.setTag("Motion",motion);NBTTagList rotation=new NBTTagList();rotation.appendTag(new NBTTagFloat(p.rotationYaw));rotation.appendTag(new NBTTagFloat(p.rotationPitch));raw.setTag("Rotation",rotation);raw.setShort("Fire",(short)fire(p));raw.setShort("Air",(short)p.getAir());s.setInteger("hurt_resistant",p.hurtResistantTime);raw.setShort("HurtTime",(short)p.hurtTime);raw.setFloat("Health",p.getHealth());raw.setFloat("AbsorptionAmount",p.getAbsorptionAmount());raw.setTag("ActiveEffects",effects(p));
        NBTTagList armor=new NBTTagList();for(ItemStack item:armor(p))armor.appendTag(item.writeToNBT(new NBTTagCompound()));raw.setTag("ArmorItems",armor);NBTTagList hands=new NBTTagList();for(ItemStack item:hands(p))hands.appendTag(item.writeToNBT(new NBTTagCompound()));raw.setTag("HandItems",hands);
        NBTTagList slots=s.getCompoundTag("form").getTagList("equipment",10);for(int i=0;i<slots.tagCount();i++){NBTTagCompound n=slots.getCompoundTagAt(i);EntityEquipmentSlot slot=EntityEquipmentSlot.values()[n.getInteger("slot")];{NBTTagCompound item=(slot.getSlotType()==EntityEquipmentSlot.Type.ARMOR?armor(p):hands(p)).get(slot.getIndex()).writeToNBT(new NBTTagCompound());item.setInteger("slot",slot.ordinal());slots.set(i,item);}}
        s.setInteger("dimension",p.dimension);s.setDouble("x",p.posX);s.setDouble("y",p.posY);s.setDouble("z",p.posZ);PossessionLedger.get(p.world).markDirty();
    }
    /** Same UUID is reused. Pending records recover interrupted releases without minting a second actor. */
    static boolean releaseCarrier(EntityPlayerMP p,NBTTagCompound s,Vec3d position){
        snapshot(p,s);s.setString("status","release_pending");s.setDouble("x",position.x);s.setDouble("y",position.y);s.setDouble("z",position.z);PossessionLedger ledger=PossessionLedger.get(p.world);ledger.markDirty();
        boolean success=spawnRelease(p.getServerWorld(),s);
        if(!success){s.setString("status","held");ledger.markDirty();}return success;
    }
    static boolean spawnRelease(WorldServer world,NBTTagCompound s){
        UUID id=UUID.fromString(s.getString("carrier"));Entity existing=world.getEntityFromUuid(id);
        if(existing!=null){if(s.getString("session").equals(existing.getEntityData().getString("pocket_release_session"))){s.setString("status","released");PossessionLedger.get(world).markDirty();return true;}world.removeEntityDangerously(existing);}
        NBTTagCompound raw=s.getCompoundTag("carrier_nbt").copy();Entity actor=EntityList.createEntityFromNBT(raw,world);
        if(!(actor instanceof EntityLivingBase))return false;
        EntityLivingBase living=(EntityLivingBase)actor;
        NBTTagList initial=s.getTagList("initial_effects",10);for(int i=0;i<initial.tagCount();i++){PotionEffect effect=PotionEffect.readCustomPotionEffectFromNBT(initial.getCompoundTagAt(i));if(effect==null)continue;for(Map.Entry<IAttribute,AttributeModifier> entry:effect.getPotion().getAttributeModifierMap().entrySet()){IAttributeInstance attribute=living.getEntityAttribute(entry.getKey());if(attribute!=null&&attribute.getModifier(entry.getValue().getID())!=null)attribute.removeModifier(entry.getValue().getID());}}
        for(PotionEffect effect:living.getActivePotionEffects())effect.getPotion().applyAttributesModifiersToEntity(living,living.getAttributeMap(),effect.getAmplifier());
        for(EntityEquipmentSlot slot:EntityEquipmentSlot.values())living.getAttributeMap().applyAttributeModifiers(living.getItemStackFromSlot(slot).getAttributeModifiers(slot));
        living.hurtResistantTime=s.getInteger("hurt_resistant");living.setHealth(raw.getFloat("Health"));living.setAbsorptionAmount(raw.getFloat("AbsorptionAmount"));
        actor.setUniqueId(id);actor.setLocationAndAngles(s.getDouble("x"),s.getDouble("y"),s.getDouble("z"),raw.getTagList("Rotation",5).getFloatAt(0),0);
        actor.getEntityData().setString("pocket_release_session",s.getString("session"));
        if(!world.spawnEntity(actor))return false;
        s.setString("status","released");PossessionLedger.get(world).markDirty();return true;
    }
    public static boolean leave(EntityPlayerMP p){if(!active(p))return false;NBTTagCompound s=state(p);Vec3d source=Spector.isActive(p)&&Spector.body(p)!=null?Spector.body(p).getPositionVector():p.getPositionVector();Vec3d free=returnSpot(p,s,source);if(free==null){message(p,"space");return false;}
        if(!releaseCarrier(p,s,source)){message(p,"release_failed");return false;}if(Spector.isActive(p))Spector.detachForPossession(p);restore(p,s,true);position(p,free.x,free.y,free.z,p.rotationYaw,p.rotationPitch);NativeMorph.publish(p);if(p.connection!=null)NetworkHandler.sync(p);return true;
    }
    private static Vec3d returnSpot(EntityPlayer p,NBTTagCompound s,Vec3d source){String key=s.getCompoundTag("origin").getCompoundTag("native").getString("active");NativeForm f=NativeMorph.find(p,key);double w=f==null?.6:f.stat("width",.6),h=f==null?1.8:f.stat("height",1.8);for(int dy=0;dy<=3;dy++)for(int x:new int[]{0,1,-1,2,-2})for(int z:new int[]{0,1,-1,2,-2}){Vec3d at=source.addVector(x,dy,z);AxisAlignedBB box=new AxisAlignedBB(at.x-w/2,at.y,at.z-w/2,at.x+w/2,at.y+h,at.z+w/2);if(p.world.getWorldBorder().contains(box)&&p.world.getCollisionBoxes(null,box).isEmpty())return at;}return null;}
    static void restore(EntityPlayerMP p,NBTTagCompound s,boolean alive){
        NBTTagCompound origin=s.getCompoundTag("origin");PlayerData.root(p).removeTag(KEY);ARMOR.remove(p);HANDS.remove(p);p.clearActivePotions();NativeMorph.restoreBorrowed(p,origin.getCompoundTag("native"));
        long age=Math.max(0,p.world.getTotalWorldTime()-origin.getLong("tick"));NBTTagList effects=origin.getTagList("effects",10).copy();for(int i=0;i<effects.tagCount();i++){NBTTagCompound n=effects.getCompoundTagAt(i);n.setInteger("Duration",(int)Math.max(0,n.getInteger("Duration")-age));}readEffects(p,effects);
        if(!MorphIntegration.isMorphed(p))BodyEffects.tick(p);p.setHealth(alive?Math.min(origin.getFloat("health"),p.getMaxHealth()):0);p.setAbsorptionAmount(alive?origin.getFloat("absorption"):0);fire(p,(int)Math.max(0,origin.getInteger("fire")-age));p.setAir(origin.getInteger("air"));p.hurtResistantTime=(int)Math.max(0,origin.getInteger("hurt_resistant")-age);p.sendPlayerAbilities();
    }
    public static boolean allowedMagic(NetAction action){return action==NetAction.TOGGLE_SPECTOR||action==NetAction.TOGGLE_THERMAL||action==NetAction.TOGGLE_ORE_SCANNER||action==NetAction.TOGGLE_SCAN_TARGET||action==NetAction.OPEN_WAREHOUSE||action==NetAction.WAREHOUSE_CLICK;}
    public static NBTTagCompound status(EntityPlayer p){NBTTagCompound s=state(p);NBTTagCompound n=new NBTTagCompound();n.setString("status",s.getString("status"));n.setString("carrier",s.getString("carrier"));if(s.hasKey("form",10)){NativeForm f=new NativeForm(s.getCompoundTag("form"));n.setTag("form",f.metadata());}return n;}
    static void message(EntityPlayer p,String key){p.sendStatusMessage(new TextComponentTranslation("pocketmod.possession."+key),true);}
    static void echo(EntityPlayerMP p,NativeForm form,NBTTagCompound origin,Vec3d pos){EntityPossessionEcho echo=new EntityPossessionEcho(p.world);echo.setup(p,form,origin.getTagList("equipment",10),pos);p.world.spawnEntity(echo);}
    static void trail(EntityPlayerMP p,Vec3d from,Vec3d to){Vec3d delta=to.subtract(from);double len=Math.min(2.5,delta.lengthVector());if(len<=0)return;Vec3d unit=delta.normalize();for(double d=0;d<len;d+=.25){Vec3d at=from.add(unit.scale(d));p.getServerWorld().spawnParticle(EnumParticleTypes.SMOKE_NORMAL,at.x,at.y+.7,at.z,2,.1,.1,.1,.005);}}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void death(LivingDeathEvent event){if(event.isCanceled()||!(event.getEntityLiving() instanceof EntityPlayerMP))return;EntityPlayerMP p=(EntityPlayerMP)event.getEntityLiving();if(!active(p))return;NBTTagCompound s=state(p);snapshot(p,s);s.setString("status","dead");PossessionLedger.get(p.world).markDirty();boolean survive=AbilityStorage.isUnlocked(p,AbilityType.POSSESSION_SURVIVAL);s.setBoolean("survived",survive);if(Spector.isActive(p))Spector.detachForPossession(p);restore(p,s,survive);if(survive){event.setCanceled(true);p.hurtResistantTime=20;}NativeMorph.publish(p);}
    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent e){if(e.phase!=TickEvent.Phase.END||e.player.world.isRemote||!(e.player instanceof EntityPlayerMP)||!active(e.player))return;EntityPlayerMP p=(EntityPlayerMP)e.player;NBTTagCompound s=state(p);s.setFloat("health",p.getHealth());if(p.ticksExisted%20==0)snapshot(p,s);if(p.ticksExisted%100==0)NativeMorph.publish(p);}
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.player instanceof EntityPlayerMP&&active(e.player)){EntityPlayerMP p=(EntityPlayerMP)e.player;if(Spector.isActive(p)){Vec3d at=Spector.body(p)==null?p.getPositionVector():Spector.body(p).getPositionVector();Spector.detachForPossession(p);position(p,at.x,at.y,at.z,p.rotationYaw,p.rotationPitch);}snapshot(p,state(p));ARMOR.remove(p);HANDS.remove(p);}}
    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent e){if(!(e.player instanceof EntityPlayerMP))return;EntityPlayerMP p=(EntityPlayerMP)e.player;PossessionLedger ledger=PossessionLedger.get(p.world);NBTTagCompound current=ledger.held(p.getUniqueID()),backup=state(p);
        if(current==null&&"held".equals(backup.getString("status"))&&!backup.getString("carrier").isEmpty()){
            NBTTagCompound known=ledger.record(UUID.fromString(backup.getString("carrier")));if(known==null){ledger.put(backup);current=backup;}else{restore(p,backup,!"dead".equals(known.getString("status"))||known.getBoolean("survived"));}
        }
        if(current!=null){if(p.isSpectator()&&!Spector.isActive(p)){GameType mode=GameType.getByID(current.getCompoundTag("origin").getInteger("game_mode"));if(mode==GameType.SPECTATOR||mode==GameType.NOT_SET)mode=GameType.SURVIVAL;p.setGameType(mode);}PlayerData.root(p).setTag(KEY,current);ARMOR.remove(p);HANDS.remove(p);Entity duplicate=p.getServerWorld().getEntityFromUuid(UUID.fromString(current.getString("carrier")));if(duplicate!=null)p.world.removeEntityDangerously(duplicate);p.clearActivePotions();NativeMorph.borrow(p,new NativeForm(current.getCompoundTag("form")));readEffects(p,current.getCompoundTag("carrier_nbt").getTagList("ActiveEffects",10));p.setHealth(current.getFloat("health"));p.setAbsorptionAmount(current.getCompoundTag("carrier_nbt").getFloat("AbsorptionAmount"));fire(p,current.getCompoundTag("carrier_nbt").getShort("Fire"));p.setAir(current.getCompoundTag("carrier_nbt").getShort("Air"));p.hurtResistantTime=current.getInteger("hurt_resistant");if(current.hasKey("x")&&current.getInteger("dimension")==p.dimension)position(p,current.getDouble("x"),current.getDouble("y"),current.getDouble("z"),p.rotationYaw,p.rotationPitch);NativeMorph.publish(p);}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void join(EntityJoinWorldEvent e){if(e.getWorld().isRemote||e.getEntity() instanceof EntityPlayer)return;PossessionLedger ledger=PossessionLedger.get(e.getWorld());NBTTagCompound record=ledger.record(e.getEntity().getUniqueID());if(record!=null){String status=record.getString("status");boolean released=(status.equals("released")||status.equals("release_pending"))&&record.getString("session").equals(e.getEntity().getEntityData().getString("pocket_release_session"));if(!released)e.setCanceled(true);}}
    @SubscribeEvent public void recover(TickEvent.WorldTickEvent e){if(e.phase!=TickEvent.Phase.END||!(e.world instanceof WorldServer)||e.world.getTotalWorldTime()%100!=0)return;for(NBTTagCompound s:PossessionLedger.get(e.world).pending()){if(s.getInteger("dimension")==e.world.provider.getDimension()&&e.world.isBlockLoaded(new BlockPos(s.getDouble("x"),s.getDouble("y"),s.getDouble("z"))))spawnRelease((WorldServer)e.world,s);}}
}
