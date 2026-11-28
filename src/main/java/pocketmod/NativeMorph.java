package pocketmod;

import java.util.*;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.attributes.*;
import net.minecraft.entity.player.*;
import net.minecraft.nbt.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Server-authoritative catalogue and reversible player body. Render bodies never enter the world. */
public final class NativeMorph {
    private static final UUID BODY=UUID.fromString("f311ec22-b711-4c26-8357-bc9947a1f151");
    private static final IAttribute[] ATTRS={SharedMonsterAttributes.MAX_HEALTH,SharedMonsterAttributes.MOVEMENT_SPEED,SharedMonsterAttributes.ATTACK_DAMAGE,SharedMonsterAttributes.ARMOR,SharedMonsterAttributes.ARMOR_TOUGHNESS};
    private static final String[] STATS={"health","speed","damage","armor","toughness"};
    private static final String DATA="native_morph";
    public static NBTTagCompound state(EntityPlayer p){NBTTagCompound root=PlayerData.root(p);if(!root.hasKey(DATA,10))root.setTag(DATA,new NBTTagCompound());return root.getCompoundTag(DATA);}
    public static List<NativeForm> forms(EntityPlayer p){List<NativeForm> out=new ArrayList<>();if(p==null)return out;NBTTagList a=state(p).getTagList("forms",10);for(int i=0;i<a.tagCount();i++)out.add(new NativeForm(a.getCompoundTagAt(i)));return out;}
    public static NativeForm find(EntityPlayer p,String key){if(p==null||key==null||key.isEmpty())return null;NBTTagList a=state(p).getTagList("forms",10);for(int i=0;i<a.tagCount();i++){NBTTagCompound n=a.getCompoundTagAt(i);if(key.equals(n.getString("key")))return new NativeForm(n);}return null;}
    public static NativeForm current(EntityPlayer p){if(p==null)return null;NativeForm borrowed=PossessionSystem.body(p);return borrowed!=null?borrowed:find(p,state(p).getString("active"));}
    /** Repeat kills update victory evidence, never duplicate a form. Deletion permits reacquisition. */
    public static boolean collect(EntityPlayer p,NativeForm form){
        if(form==null||!PocketConfig.morphEnabled||!AbilityStorage.isUnlocked(p,AbilityType.MORPHISM))return false;
        NBTTagCompound s=state(p);NBTTagList a=s.getTagList("forms",10);
        for(int i=0;i<a.tagCount();i++){NBTTagCompound n=a.getCompoundTagAt(i);if(n.getString("key").equals(form.key())){n.setInteger("victories",Math.min(2,n.getInteger("victories")+1));s.setTag("forms",a);return false;}}
        a.appendTag(form.data.copy());s.setTag("forms",a);return true;
    }
    public static net.minecraft.entity.EnumCreatureAttribute creature(Object object){
        if(!(object instanceof EntityPlayer))return null;EntityPlayer p=(EntityPlayer)object;if(p.world==null)return null;
        NBTTagCompound data;
        if(p.world.isRemote)data=p.getEntityData().getCompoundTag("pocket_native_body");else {NativeForm f=current(p);if(f==null)return null;data=f.data;}
        if(data.getString("key").isEmpty())return null;
        try{return net.minecraft.entity.EnumCreatureAttribute.valueOf(data.getString("creature"));}catch(IllegalArgumentException ex){return net.minecraft.entity.EnumCreatureAttribute.UNDEFINED;}
    }
    public static boolean keepDimensions(Object object){
        if(!(object instanceof EntityPlayer))return false;EntityPlayer p=(EntityPlayer)object;
        if(p.world==null)return false;
        NBTTagCompound n;
        if(p.world.isRemote)n=p.getEntityData().getCompoundTag("pocket_native_body");
        else {NativeForm f=current(p);if(f==null)return false;n=f.data;}
        if(n.getString("key").isEmpty())return false;
        float w=n.getFloat("width"),h=n.getFloat("height"),eye=n.getFloat("eye");
        if(!Float.isFinite(w)||!Float.isFinite(h)||w<=0||h<=0)return false;
        dimensions(p,w,h,eye);return true;
    }
    public static boolean fits(EntityPlayer p,float w,float h){return p.world.getCollisionBoxes(p,box(p,w,h)).isEmpty();}
    private static AxisAlignedBB box(EntityPlayer p,float w,float h){return new AxisAlignedBB(p.posX-w/2,p.posY,p.posZ-w/2,p.posX+w/2,p.posY+h,p.posZ+w/2);}
    static void dimensions(EntityPlayer p,float w,float h,float eye){p.width=w;p.height=h;p.eyeHeight=eye;p.setEntityBoundingBox(box(p,w,h));}
    public static boolean transform(EntityPlayerMP p,String key){
        if(p==null||PossessionSystem.active(p)||!p.isEntityAlive()||!PocketConfig.morphEnabled||!AbilityStorage.isUnlocked(p,AbilityType.MORPHISM)||p.isRiding()||p.isSpectator()||TemporalSystem.busy(p)||PocketDimensionManager.isPocketDimension(p.dimension))return false;
        NativeForm f=find(p,key);if(f==null||f.create(p.world)==null)return false;
        if(key.equals(state(p).getString("active"))){demorph(p);return true;}
        if(!fits(p,(float)f.stat("width",.6),(float)f.stat("height",1.8))){say(p,"space");return false;}
        double cost=MorphIntegration.morphCost()*Mana.getPriceMultiplier(p);if(!Mana.spend(p,cost)){p.sendStatusMessage(new TextComponentTranslation("pocketmod.msg.no_mana",(int)Math.ceil(cost)),true);return false;}
        NBTTagCompound s=state(p);
        boolean wasHuman=s.getString("active").isEmpty();
        MorphIntegration.suppressAbilities(p);BodyEffects.suppressForMorph(p);
        if(wasHuman)saveHuman(p,s);else restorePotions(p,s);
        s.setString("active",key);s.setString("last",key);s.setLong("cooldown",f.data.getLong("cooldown"));apply(p,f,true);s.setBoolean("applied",true);p.sendPlayerAbilities();publish(p);return true;
    }
    private static void saveHuman(EntityPlayer p,NBTTagCompound s){s.removeTag("human_potion_16");s.removeTag("human_potion_8");s.setBoolean("flying",p.capabilities.isFlying);s.setBoolean("allowFlying",p.capabilities.allowFlying);s.setFloat("flySpeed",p.capabilities.getFlySpeed());s.setFloat("step",p.stepHeight);s.setLong("human_tick",p.world.getTotalWorldTime());
        for(net.minecraft.potion.Potion potion:new net.minecraft.potion.Potion[]{net.minecraft.init.MobEffects.NIGHT_VISION,net.minecraft.init.MobEffects.JUMP_BOOST}){net.minecraft.potion.PotionEffect effect=p.getActivePotionEffect(potion);if(effect!=null)s.setTag("human_potion_"+net.minecraft.potion.Potion.getIdFromPotion(potion),effect.writeCustomPotionEffectToNBT(new NBTTagCompound()));}}
    private static void modifiers(EntityPlayer p,NativeForm f){
        float ratio=p.getHealth()/Math.max(1,p.getMaxHealth());
        for(int i=0;i<ATTRS.length;i++){
            IAttributeInstance a=p.getEntityAttribute(ATTRS[i]);if(a==null)continue;
            if(a.getModifier(BODY)!=null)a.removeModifier(BODY);
            if(f!=null){double target=f.data.getDouble(STATS[i]);if(!Double.isFinite(target))continue;target=Math.max(i==0?1:0,Math.min(i==0?2048:i==1?2:2048,target));a.applyModifier(new AttributeModifier(BODY,"Pocket native body",bodyDelta(a,target),0).setSaved(true));}
        }
        p.setHealth(Math.max(0,Math.min(p.getMaxHealth(),ratio*p.getMaxHealth())));
    }
    private static double bodyDelta(IAttributeInstance a,double target){
        double add=0,scale1=0,scale2=1;for(AttributeModifier m:a.getModifiers()){if(m.getOperation()==0)add+=m.getAmount();else if(m.getOperation()==1)scale1+=m.getAmount();else if(m.getOperation()==2)scale2*=1+m.getAmount();}double scale=(1+scale1)*scale2;return Math.abs(scale)<1e-12?0:target/scale-a.getBaseValue()-add;
    }
    static void borrowedAttributes(EntityPlayer p,NativeForm f){modifiers(p,f);}
    private static void apply(EntityPlayer p,NativeForm f,boolean health){if(health)modifiers(p,f);dimensions(p,(float)f.stat("width",.6),(float)f.stat("height",1.8),(float)f.stat("eye",1.62));p.stepHeight=NativeMorphPowers.has(f,"step")?1:.6f;NativeMorphPowers.configure(p,f);}
    static void borrow(EntityPlayerMP p,NativeForm form){
        NBTTagCompound n=state(p);if(n.getString("active").isEmpty()&&!n.getBoolean("borrow_base"))saveHuman(p,n);
        n.setBoolean("borrow_base",true);MorphIntegration.suppressAbilities(p);BodyEffects.suppressForMorph(p);apply(p,form,true);n.setLong("cooldown",PossessionSystem.state(p).getLong("cooldown"));n.setBoolean("applied",true);p.sendPlayerAbilities();
    }
    static void restoreBorrowed(EntityPlayerMP p,NBTTagCompound original){
        NBTTagList forms=state(p).getTagList("forms",10);NBTTagCompound restored=original.copy();restored.setTag("forms",forms);PlayerData.root(p).setTag(DATA,restored);
        NativeForm f=find(p,restored.getString("active"));if(f==null)clear(p);else {apply(p,f,true);restored.setBoolean("applied",true);}
    }
    public static void demorph(EntityPlayerMP p){
        if(p!=null&&PossessionSystem.active(p)){PossessionSystem.leave(p);return;}
        if(p==null||state(p).getString("active").isEmpty())return;
        // Never force a human-sized hitbox into a solid ceiling. The free return remains available.
        if(p.isEntityAlive()&&!fits(p,.6f,1.8f)){say(p,"space");return;}
        clear(p);publish(p);
    }
    private static void restorePotions(EntityPlayer p,NBTTagCompound s){
        for(net.minecraft.potion.Potion potion:new net.minecraft.potion.Potion[]{net.minecraft.init.MobEffects.NIGHT_VISION,net.minecraft.init.MobEffects.JUMP_BOOST}){
            net.minecraft.potion.PotionEffect effect=p.getActivePotionEffect(potion);
            if(effect!=null&&effect.getIsAmbient()&&!effect.doesShowParticles()&&effect.getDuration()<=220)p.removePotionEffect(potion);
            String key="human_potion_"+net.minecraft.potion.Potion.getIdFromPotion(potion);
            if(s.hasKey(key,10)){NBTTagCompound n=s.getCompoundTag(key).copy();n.setInteger("Duration",n.getInteger("Duration")-(int)Math.max(0,p.world.getTotalWorldTime()-s.getLong("human_tick")));net.minecraft.potion.PotionEffect old=net.minecraft.potion.PotionEffect.readCustomPotionEffectFromNBT(n);if(old!=null&&old.getDuration()>0)p.addPotionEffect(old);}
        }
    }
    private static void clear(EntityPlayer p){NBTTagCompound s=state(p);restorePotions(p,s);modifiers(p,null);dimensions(p,.6f,1.8f,1.62f);p.stepHeight=s.hasKey("step")?s.getFloat("step"):.6f;
        if(!p.isCreative()&&!p.isSpectator()){p.capabilities.allowFlying=s.getBoolean("allowFlying");p.capabilities.isFlying=s.getBoolean("flying")&&p.capabilities.allowFlying;p.capabilities.setFlySpeed(s.hasKey("flySpeed")?s.getFloat("flySpeed"):.05f);}
        s.removeTag("active");s.removeTag("applied");if(p instanceof EntityPlayerMP)((EntityPlayerMP)p).sendPlayerAbilities();}
    public static void action(EntityPlayerMP p,int op,String key){
        if(op==1){demorph(p);return;}if(op==5){publish(p);if(p.connection!=null)NetworkHandler.CHANNEL_INSTANCE.sendTo(new NativeMorphMessage(p.getUniqueID(),state(p),"fullcatalog"),p);return;}
        if(op==6){NativeForm f=find(p,key);if(f!=null)NetworkHandler.CHANNEL_INSTANCE.sendTo(new NativeMorphMessage(p.getUniqueID(),f.data,"preview"),p);return;}
        if(op==0){transform(p,key);return;}if(op==4){if(TemporalSystem.canMove(p))NativeMorphPowers.activate(p);return;}
        NativeForm f=find(p,key);if(f==null)return;
        if(op==2){if(PossessionSystem.active(p)&&key.equals(PossessionSystem.state(p).getCompoundTag("origin").getCompoundTag("native").getString("active")))return;if(key.equals(state(p).getString("active"))){demorph(p);if(key.equals(state(p).getString("active")))return;}NBTTagList a=state(p).getTagList("forms",10);for(int i=a.tagCount()-1;i>=0;i--)if(a.getCompoundTagAt(i).getString("key").equals(key))a.removeTag(i);}
        else if(op==3){NBTTagList a=state(p).getTagList("forms",10);for(int i=0;i<a.tagCount();i++){NBTTagCompound n=a.getCompoundTagAt(i);if(n.getString("key").equals(key))n.setBoolean("favorite",!n.getBoolean("favorite"));}}
        publish(p);
    }
    public static NBTTagCompound catalogue(EntityPlayer p){NBTTagCompound s=state(p).copy();NBTTagList a=new NBTTagList();for(NativeForm f:forms(p))a.appendTag(f.metadata());s.setTag("forms",a);return s;}
    public static void publish(EntityPlayerMP p){
        if(p.connection==null)return;
        NetworkHandler.CHANNEL_INSTANCE.sendTo(new NativeMorphMessage(p.getUniqueID(),catalogue(p),"catalog"),p);
        NativeForm f=current(p);NativeMorphMessage body=new NativeMorphMessage(p.getUniqueID(),f==null?new NBTTagCompound():f.data,"body");
        NetworkHandler.CHANNEL_INSTANCE.sendToAllTracking(body,p);NetworkHandler.CHANNEL_INSTANCE.sendTo(body,p);
    }
    static void say(EntityPlayer p,String key){p.sendStatusMessage(new TextComponentTranslation("pocketmod.morph."+key),true);}
    @SubscribeEvent(priority=EventPriority.LOWEST) public void killed(LivingDeathEvent e){
        if(e.isCanceled()||e.getEntityLiving().world.isRemote)return;
        if(e.getEntityLiving() instanceof EntityPlayerMP){EntityPlayerMP p=(EntityPlayerMP)e.getEntityLiving();if(!state(p).getString("active").isEmpty()){clear(p);publish(p);}return;}
        Entity source=e.getSource().getTrueSource();if(!(source instanceof EntityPlayerMP))return;
        EntityPlayerMP p=(EntityPlayerMP)source;
        if(e.getEntityLiving().getEntityData().getBoolean("pocket_native_copy"))return;
        PossessionSystem.recordVictory(p,e.getEntityLiving());
        if(!AbilityStorage.isUnlocked(p,AbilityType.MORPHISM)||!PocketConfig.morphEnabled)return;
        NativeForm f=NativeForm.capture(e.getEntityLiving());if(f==null)return;
        if(collect(p,f)){p.sendStatusMessage(new TextComponentTranslation("pocketmod.morph.acquired",f.name()),true);}publish(p);
    }
    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||e.player.world.isRemote||!(e.player instanceof EntityPlayerMP))return;
        EntityPlayerMP p=(EntityPlayerMP)e.player;NativeForm f=current(p);if(f==null)return;
        if(!PocketConfig.morphEnabled||!AbilityStorage.isUnlocked(p,AbilityType.MORPHISM)){demorph(p);return;}
        // Vanilla recalculates standing/sneaking dimensions each tick; apply the body after that.
        if(!state(p).getBoolean("applied")){apply(p,f,true);state(p).setBoolean("applied",true);publish(p);}else apply(p,f,false);
        if(PossessionSystem.active(p))PossessionSystem.refreshStats(p,f);
        NativeMorphPowers.tick(p,f);
    }
    @SubscribeEvent public void join(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent e){if(e.player instanceof EntityPlayerMP){state(e.player).removeTag("applied");publish((EntityPlayerMP)e.player);}}
    @SubscribeEvent public void respawn(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerRespawnEvent e){if(e.player instanceof EntityPlayerMP){state(e.player).removeTag("applied");publish((EntityPlayerMP)e.player);}}
    @SubscribeEvent public void dimension(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerChangedDimensionEvent e){if(e.player instanceof EntityPlayerMP){state(e.player).removeTag("applied");publish((EntityPlayerMP)e.player);}}
    @SubscribeEvent public void clone(PlayerEvent.Clone e){NBTTagCompound n=state(e.getOriginal()).copy();n.removeTag("applied");if(e.isWasDeath())n.removeTag("active");PlayerData.root(e.getEntityPlayer()).setTag(DATA,n);}
    @SubscribeEvent public void tracking(PlayerEvent.StartTracking e){if(e.getTarget() instanceof EntityPlayerMP&&e.getEntityPlayer() instanceof EntityPlayerMP){NativeForm f=current((EntityPlayer)e.getTarget());NetworkHandler.CHANNEL_INSTANCE.sendTo(new NativeMorphMessage(e.getTarget().getUniqueID(),f==null?new NBTTagCompound():f.data,"body"),(EntityPlayerMP)e.getEntityPlayer());}}
    @SubscribeEvent public void hurt(LivingAttackEvent e){if(e.getEntityLiving() instanceof EntityPlayer){NativeForm f=current((EntityPlayer)e.getEntityLiving());if(f!=null&&((e.getSource().isFireDamage()&&NativeMorphPowers.has(f,"fireproof"))||(e.getSource()==DamageSource.DROWN&&NativeMorphPowers.has(f,"waterbreath"))||(e.getSource()==DamageSource.FALL&&NativeMorphPowers.has(f,"nofall"))))e.setCanceled(true);}}
    @SubscribeEvent public void spit(net.minecraftforge.event.entity.ProjectileImpactEvent e){
        Entity projectile=e.getEntity();if(projectile.world.isRemote||!(projectile instanceof net.minecraft.entity.projectile.EntityLlamaSpit)||!projectile.getEntityData().hasUniqueId("pocket_morph_owner"))return;
        EntityPlayer owner=projectile.world.getPlayerEntityByUUID(projectile.getEntityData().getUniqueId("pocket_morph_owner"));
        Entity hit=e.getRayTraceResult().entityHit;
        if(hit!=null&&owner!=null&&hit!=owner)hit.attackEntityFrom(DamageSource.causeIndirectDamage(projectile,owner).setProjectile(),1);
        e.setCanceled(true);if(hit!=owner)projectile.setDead();
    }
    @SubscribeEvent public void hit(LivingHurtEvent e){if(e.getSource().getTrueSource() instanceof EntityPlayer&&"player".equals(e.getSource().damageType)){NativeForm f=current((EntityPlayer)e.getSource().getTrueSource());if(f!=null)NativeMorphPowers.melee(f,e.getEntityLiving());}}
}
