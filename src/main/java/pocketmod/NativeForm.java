package pocketmod;

import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.*;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/** Persistent body description, independent of the world entity and of any morph mod. */
public final class NativeForm {
    public final NBTTagCompound data;
    public NativeForm(NBTTagCompound data) { this.data=data.copy(); }
    public String key(){return data.getString("key");}
    public String type(){return data.getString("type");}
    public String name(){return data.getString("name");}
    public String mod(){int i=type().indexOf(':');return i<0?"minecraft":type().substring(0,i);}
    public String category(){return data.getString("category");}
    public double stat(String name,double fallback){double v=data.getDouble(name);return Double.isFinite(v)&&v>0?v:fallback;}
    public NBTTagCompound metadata(){NBTTagCompound n=data.copy();n.removeTag("body");return n;}
    public EntityLivingBase create(World world){
        if(world==null||!data.hasKey("body",10))return null;
        try {
            NBTTagCompound n=data.getCompoundTag("body").copy();n.setString("id",type());
            Entity e=EntityList.createEntityFromNBT(n,world);
            if(!(e instanceof EntityLivingBase)||e instanceof EntityPlayer)return null;
            EntityLivingBase body=(EntityLivingBase)e;body.setHealth(body.getMaxHealth());return body;
        }catch(RuntimeException ex){return null;}
    }
    public static NativeForm capture(EntityLivingBase e){
        ResourceLocation id=EntityList.getKey(e);if(id==null||e instanceof EntityPlayer)return null;
        NBTTagCompound raw=new NBTTagCompound();
        try{e.writeToNBT(raw);}catch(RuntimeException ex){return null;}
        // Templates are display-only. Never spawn, tick, loot or transfer their inventory/capabilities.
        for(String k:Arrays.asList("UUIDMost","UUIDLeast","Pos","Motion","Rotation","Passengers","Riding","Leash","Leashed","OwnerUUID","Owner","LoveCause","InLove","DeathLootTable","DeathLootTableSeed","ForgeCaps","ForgeData","Items","Inventory","HandItems","ArmorItems","HandDropChances","ArmorDropChances","Offers","Attributes","ActiveEffects","Brain","CustomName"))raw.removeTag(k);
        raw.setBoolean("NoAI",true);NBTTagCompound marker=new NBTTagCompound();marker.setBoolean("pocket_native_copy",true);raw.setTag("ForgeData",marker);
        raw.setString("id",id.toString());raw.setShort("DeathTime",(short)0);raw.setShort("HurtTime",(short)0);raw.setShort("Fire",(short)0);raw.setFloat("Health",e.getMaxHealth());
        if(raw.toString().length()>16384)return null;
        NBTTagCompound d=new NBTTagCompound();d.setString("type",id.toString());d.setString("name",e.getName());d.setTag("body",raw);
        StringBuilder variant=new StringBuilder(id.toString()).append("/child=").append(e.isChild());
        for(String k:Arrays.asList("Variant","Color","Profession","Career","Size","RabbitType","CatType","SkeletonType","ZombieType","VillagerProfession","Type","Elder","Saddle","Sheared"))if(raw.hasKey(k))variant.append('/').append(k).append('=').append(raw.getTag(k));
        d.setString("key",UUID.nameUUIDFromBytes(variant.toString().getBytes(StandardCharsets.UTF_8)).toString());
        d.setFloat("width",Math.max(.1f,Math.min(16,e.width)));d.setFloat("height",Math.max(.1f,Math.min(32,e.height)));
        d.setFloat("eye",Math.max(.05f,Math.min(e.height,e.getEyeHeight())));
        d.setDouble("health",e.getMaxHealth());d.setDouble("speed",attribute(e,SharedMonsterAttributes.MOVEMENT_SPEED,.1));
        d.setDouble("damage",attribute(e,SharedMonsterAttributes.ATTACK_DAMAGE,1));d.setDouble("armor",attribute(e,SharedMonsterAttributes.ARMOR,0));
        d.setDouble("toughness",attribute(e,SharedMonsterAttributes.ARMOR_TOUGHNESS,0));
        d.setBoolean("flies",e instanceof net.minecraft.entity.EntityFlying||e instanceof net.minecraft.entity.passive.EntityAmbientCreature);
        d.setBoolean("fireproof",e.isImmuneToFire());d.setBoolean("waterbreath",e.canBreatheUnderwater());d.setBoolean("undead",e.isEntityUndead());d.setString("creature",e.getCreatureAttribute().name());
        d.setString("category", e instanceof net.minecraft.entity.monster.IMob?"hostile":e instanceof net.minecraft.entity.passive.EntityAnimal?"animal":"other");
        d.setInteger("victories",1);return new NativeForm(d);
    }
    private static double attribute(EntityLivingBase e,net.minecraft.entity.ai.attributes.IAttribute a,double fallback){
        net.minecraft.entity.ai.attributes.IAttributeInstance i=e.getEntityAttribute(a);return i==null?fallback:i.getAttributeValue();
    }
}
