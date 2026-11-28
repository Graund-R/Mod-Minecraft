package pocketmod;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.entity.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.util.text.translation.I18n;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.client.registry.*;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.*;
import org.lwjgl.input.Keyboard;

@SideOnly(Side.CLIENT)
public final class PossessionClient {
    public static KeyBinding possess,release;
    public static void renderers(){RenderingRegistry.registerEntityRenderingHandler(EntityPossessionEcho.class,EchoRenderer::new);}
    public static void register(){possess=new KeyBinding("key.pocketmod.possession",Keyboard.KEY_P,"key.categories.pocketmod");release=new KeyBinding("key.pocketmod.possession_release",Keyboard.KEY_NONE,"key.categories.pocketmod");ClientRegistry.registerKeyBinding(possess);ClientRegistry.registerKeyBinding(release);net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new PossessionClient());}
    public static void leave(){NetworkHandler.action(NetAction.POSSESSION,1,0,0,"");}
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END)return;Minecraft mc=Minecraft.getMinecraft();if(mc.player==null||mc.world==null||mc.currentScreen!=null)return;
        if(release.isPressed())leave();if(!possess.isPressed())return;
        if(net.minecraft.client.gui.GuiScreen.isShiftKeyDown()){leave();return;}
        EntityLivingBase target=target(mc.player);if(target==null){mc.player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("pocketmod.possession.aim"),true);return;}
        NetworkHandler.action(NetAction.POSSESSION,0,target.getEntityId(),0,"");
    }
    private static EntityLivingBase target(EntityPlayer p){
        double range=PossessionSystem.range(p);Vec3d start=p.getPositionEyes(1),end=start.add(p.getLookVec().scale(range));EntityLivingBase found=null;double best=range;
        for(EntityLivingBase e:p.world.getEntitiesWithinAABB(EntityLivingBase.class,p.getEntityBoundingBox().expand(p.getLookVec().x*range,p.getLookVec().y*range,p.getLookVec().z*range).grow(1))){if(e==p||e instanceof EntityPlayer||e instanceof EntityDecoy||!e.isEntityAlive())continue;RayTraceResult hit=e.getEntityBoundingBox().grow(.15).calculateIntercept(start,end);if(hit==null)continue;double d=start.distanceTo(hit.hitVec);if(d<best&&(p.canEntityBeSeen(e)||Thermal.isOn(p)||Spector.isActive(p))){best=d;found=e;}}
        return found;
    }
    @SubscribeEvent public void hud(RenderGameOverlayEvent.Post e){Minecraft mc=Minecraft.getMinecraft();if(e.getType()!=RenderGameOverlayEvent.ElementType.ALL||mc.player==null||mc.gameSettings.hideGUI)return;if(PossessionSystem.active(mc.player))mc.fontRenderer.drawStringWithShadow(I18n.translateToLocal("pocketmod.possession.hud")+" — Shift+"+possess.getDisplayName(),8,e.getResolution().getScaledHeight()-82,0xBD9DE8);}
    private static final class EchoPlayer extends EntityOtherPlayerMP {
        private final UUID owner;
        EchoPlayer(net.minecraft.world.World w,UUID owner,UUID visualId){super(w,new GameProfile(visualId,""));this.owner=owner;}
        public ResourceLocation getLocationSkin(){EntityPlayer p=world.getPlayerEntityByUUID(owner);return p instanceof AbstractClientPlayer?((AbstractClientPlayer)p).getLocationSkin():super.getLocationSkin();}
        public String getSkinType(){EntityPlayer p=world.getPlayerEntityByUUID(owner);return p instanceof AbstractClientPlayer?((AbstractClientPlayer)p).getSkinType():super.getSkinType();}
    }
    private static final class EchoRenderer extends Render<EntityPossessionEcho> {
        private final Map<UUID,EntityLivingBase> models=new HashMap<>();
        EchoRenderer(RenderManager manager){super(manager);shadowSize=0;}
        protected ResourceLocation getEntityTexture(EntityPossessionEcho e){return new ResourceLocation("minecraft:textures/entity/steve.png");}
        public void doRender(EntityPossessionEcho e,double x,double y,double z,float yaw,float partial){NBTTagCompound n=e.appearance();if(!n.hasUniqueId("owner"))return;EntityLivingBase model=models.get(e.getUniqueID());if(model==null||model.world!=e.world){if(n.hasKey("form",10))model=new NativeForm(n.getCompoundTag("form")).create(e.world);else model=new EchoPlayer(e.world,n.getUniqueId("owner"),e.getUniqueID());if(model==null)return;models.put(e.getUniqueID(),model);if(models.size()>128)models.entrySet().removeIf(entry->e.world.getEntityByID(entry.getValue().getEntityId())==null&&!entry.getKey().equals(e.getUniqueID()));}
            model.setPosition(e.posX,e.posY,e.posZ);model.ticksExisted=e.ticksExisted;model.rotationYaw=n.getFloat("yaw");model.prevRotationYaw=model.rotationYaw;model.renderYawOffset=model.rotationYaw;model.prevRenderYawOffset=model.rotationYaw;model.rotationYawHead=n.getFloat("head");model.prevRotationYawHead=model.rotationYawHead;model.rotationPitch=n.getFloat("pitch");model.prevRotationPitch=model.rotationPitch;model.setSneaking(n.getBoolean("sneak"));
            NBTTagList equipment=n.getTagList("equipment",10);for(int i=0;i<equipment.tagCount();i++){NBTTagCompound item=equipment.getCompoundTagAt(i);int slot=item.getInteger("slot");if(slot>=0&&slot<EntityEquipmentSlot.values().length)model.setItemStackToSlot(EntityEquipmentSlot.values()[slot],new ItemStack(item));}
            GlStateManager.pushMatrix();try{renderManager.renderEntity(model,x,y,z,model.rotationYaw,partial,false);}finally{GlStateManager.popMatrix();}
        }
    }
}
