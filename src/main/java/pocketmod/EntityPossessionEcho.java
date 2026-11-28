package pocketmod;

import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.*;
import net.minecraft.network.datasync.*;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Inert appearance left on first departure; never owns items or yields kills, souls or loot. */
public final class EntityPossessionEcho extends Entity {
    private static final DataParameter<NBTTagCompound> LOOK=EntityDataManager.createKey(EntityPossessionEcho.class,DataSerializers.COMPOUND_TAG);
    public EntityPossessionEcho(World world){super(world);setSize(.01f,.01f);setNoGravity(true);}
    protected void entityInit(){dataManager.register(LOOK,new NBTTagCompound());}
    public NBTTagCompound appearance(){return dataManager.get(LOOK);}
    public void setup(EntityPlayer p,NativeForm form,NBTTagList equipment,Vec3d position){NBTTagCompound n=new NBTTagCompound();n.setUniqueId("owner",p.getUniqueID());if(form!=null)n.setTag("form",form.data.copy());n.setTag("equipment",equipment.copy());n.setBoolean("sneak",p.isSneaking());n.setFloat("pitch",p.rotationPitch);n.setFloat("head",p.rotationYawHead);n.setFloat("yaw",p.renderYawOffset);dataManager.set(LOOK,n);setLocationAndAngles(position.x,position.y,position.z,p.rotationYaw,p.rotationPitch);getEntityData().setBoolean("pocket_possession_echo",true);}
    public void onUpdate(){super.onUpdate();if(!world.isRemote&&ticksExisted>=400)setDead();}
    protected void readEntityFromNBT(NBTTagCompound n){}
    protected void writeEntityToNBT(NBTTagCompound n){}
    public boolean writeToNBTOptional(NBTTagCompound n){return false;}
    public boolean isInRangeToRenderDist(double distance){return distance<96*96;}
    public net.minecraft.util.math.AxisAlignedBB getRenderBoundingBox(){return getEntityBoundingBox().grow(8);}
    public boolean canBeCollidedWith(){return false;}
    public boolean canBePushed(){return false;}
}
