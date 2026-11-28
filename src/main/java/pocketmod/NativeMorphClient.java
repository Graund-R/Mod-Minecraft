package pocketmod;

import java.util.*;
import org.lwjgl.input.Keyboard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.*;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.*;
import net.minecraft.util.text.translation.I18n;
import net.minecraftforge.client.event.*;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.*;

/** All render-only entity instances stay on the client, outside loadedEntityList. */
@SideOnly(Side.CLIENT)
public final class NativeMorphClient {
    private static final Map<UUID,NativeForm> BODIES=new HashMap<>();
    private static final Set<String> FAILED=new HashSet<>();
    private static final Map<UUID,EntityLivingBase> MODELS=new HashMap<>();
    static final Map<String,NativeForm> PREVIEWS=new HashMap<>();
    private static Object world;
    private static boolean openPending;
    public static void open(){openPending=true;send(5,"");}
    public static KeyBinding catalog,action,quick;
    public static void register(){catalog=new KeyBinding("key.pocketmod.morph_catalog",Keyboard.KEY_M,"key.categories.pocketmod");action=new KeyBinding("key.pocketmod.morph_action",Keyboard.KEY_N,"key.categories.pocketmod");quick=new KeyBinding("key.pocketmod.morph_quick",Keyboard.KEY_NONE,"key.categories.pocketmod");ClientRegistry.registerKeyBinding(catalog);ClientRegistry.registerKeyBinding(action);ClientRegistry.registerKeyBinding(quick);net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new NativeMorphClient());}
    public static void send(int op,String key){NetworkHandler.action(NetAction.NATIVE_MORPH,op,0,0,key);}
    public static void receive(NativeMorphMessage m){Minecraft mc=Minecraft.getMinecraft();if(mc.world==null||m.data==null)return;ensureWorld(mc);
        if(m.kind.equals("fullcatalog")){if(mc.player!=null&&mc.player.getUniqueID().equals(m.player)){NBTTagList forms=m.data.getTagList("forms",10);for(int i=0;i<forms.tagCount();i++){NativeForm f=new NativeForm(forms.getCompoundTagAt(i));PREVIEWS.put(f.key(),f);}if(openPending){openPending=false;mc.displayGuiScreen(new MorphCatalogGui(mc.player));}}return;}
        if(m.kind.equals("preview")){NativeForm f=new NativeForm(m.data);PREVIEWS.put(f.key(),f);return;}
        if(m.kind.equals("catalog")){if(mc.player!=null&&mc.player.getUniqueID().equals(m.player))PlayerData.root(mc.player).setTag("native_morph",m.data.copy());return;}
        if(!m.kind.equals("body"))return;
        MODELS.remove(m.player);if(m.data.getString("key").isEmpty())BODIES.remove(m.player);else{NativeForm f=new NativeForm(m.data);BODIES.put(m.player,f);PREVIEWS.put(f.key(),f);}
        EntityPlayer p=mc.world.getPlayerEntityByUUID(m.player);if(p!=null){PossessionSystem.refreshClientEquipment(p);p.getEntityData().setTag("pocket_native_body",m.data.copy());if(m.data.getString("key").isEmpty())NativeMorph.dimensions(p,.6f,1.8f,1.62f);}
    }
    private static void ensureWorld(Minecraft mc){if(world!=mc.world){BODIES.clear();MODELS.clear();PREVIEWS.clear();world=mc.world;}}
    static EntityLivingBase model(NativeForm f){return f==null?null:f.create(Minecraft.getMinecraft().world);}
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END)return;Minecraft mc=Minecraft.getMinecraft();ensureWorld(mc);if(mc.player==null)return;
        for(Map.Entry<UUID,NativeForm> entry:BODIES.entrySet()){EntityPlayer p=mc.world.getPlayerEntityByUUID(entry.getKey());if(p==null)continue;NativeForm f=entry.getValue();if(!f.key().equals(p.getEntityData().getCompoundTag("pocket_native_body").getString("key")))p.getEntityData().setTag("pocket_native_body",f.data.copy());NativeMorph.dimensions(p,(float)f.stat("width",.6),(float)f.stat("height",1.8),(float)f.stat("eye",1.62));}
        NativeForm own=BODIES.get(mc.player.getUniqueID());if(own!=null)NativeMorphPowers.movement(mc.player,own);
        if(mc.currentScreen!=null)return;
        if(catalog.isPressed())open();
        if(action.isPressed())send(4,"");
        if(quick.isPressed())PocketDoorNetwork.quickMorph();
    }
    static boolean renderCarrierDecoy(EntityDecoy e,double x,double y,double z,float yaw,float partial){
        NativeForm form=BODIES.get(e.getOwnerUuid());if(!e.isBody()||form==null||!form.data.getBoolean("possessed"))return false;
        EntityLivingBase body=MODELS.get(e.getUniqueID());if(body==null||body.world!=e.world){body=form.create(e.world);if(body==null)return false;MODELS.put(e.getUniqueID(),body);}
        body.setPosition(e.posX,e.posY,e.posZ);body.ticksExisted=e.ticksExisted;body.rotationYaw=yaw;body.renderYawOffset=yaw;body.rotationYawHead=yaw;body.setInvisible(false);
        NBTTagList items=form.data.getTagList("equipment",10);for(int i=0;i<items.tagCount();i++){NBTTagCompound item=items.getCompoundTagAt(i);int slot=item.getInteger("slot");if(slot>=0&&slot<EntityEquipmentSlot.values().length)body.setItemStackToSlot(EntityEquipmentSlot.values()[slot],new net.minecraft.item.ItemStack(item));}
        try{Minecraft.getMinecraft().getRenderManager().renderEntity(body,x,y,z,yaw,partial,false);return true;}catch(RuntimeException ex){return false;}
    }
    @SubscribeEvent public void render(RenderPlayerEvent.Pre e){EntityPlayer p=e.getEntityPlayer();NativeForm form=BODIES.get(p.getUniqueID());if(form==null||FAILED.contains(form.type()))return;
        EntityLivingBase body=MODELS.get(p.getUniqueID());if(body==null||body.world!=p.world){body=form.create(p.world);if(body==null)return;MODELS.put(p.getUniqueID(),body);}
        body.ticksExisted=p.ticksExisted;body.setPosition(p.posX,p.posY,p.posZ);body.prevPosX=p.prevPosX;body.prevPosY=p.prevPosY;body.prevPosZ=p.prevPosZ;
        body.rotationYaw=p.rotationYaw;body.prevRotationYaw=p.prevRotationYaw;body.rotationPitch=p.rotationPitch;body.prevRotationPitch=p.prevRotationPitch;
        body.renderYawOffset=p.renderYawOffset;body.prevRenderYawOffset=p.prevRenderYawOffset;body.rotationYawHead=p.rotationYawHead;body.prevRotationYawHead=p.prevRotationYawHead;
        body.limbSwing=p.limbSwing;body.limbSwingAmount=p.limbSwingAmount;body.prevLimbSwingAmount=p.prevLimbSwingAmount;body.swingProgress=p.swingProgress;body.prevSwingProgress=p.prevSwingProgress;
        body.onGround=p.onGround;body.motionX=p.motionX;body.motionY=p.motionY;body.motionZ=p.motionZ;body.hurtTime=p.hurtTime;body.deathTime=p.deathTime;body.setSneaking(p.isSneaking());body.setSprinting(p.isSprinting());body.setInvisible(p.isInvisible());body.setGlowing(p.isGlowing());
        // Actual player equipment is rendered, never extracted from a captured mob.
        if(form.data.getBoolean("possessed")){
            NBTTagList equipment=form.data.getTagList("equipment",10);for(int i=0;i<equipment.tagCount();i++){NBTTagCompound item=equipment.getCompoundTagAt(i);int slot=item.getInteger("slot");if(slot>=0&&slot<EntityEquipmentSlot.values().length)body.setItemStackToSlot(EntityEquipmentSlot.values()[slot],new net.minecraft.item.ItemStack(item));}
            if(!p.getHeldItemMainhand().isEmpty())body.setItemStackToSlot(EntityEquipmentSlot.MAINHAND,p.getHeldItemMainhand());if(!p.getHeldItemOffhand().isEmpty())body.setItemStackToSlot(EntityEquipmentSlot.OFFHAND,p.getHeldItemOffhand());
        }else for(EntityEquipmentSlot slot:EntityEquipmentSlot.values())body.setItemStackToSlot(slot,p.getItemStackFromSlot(slot));
        if(body instanceof net.minecraft.entity.passive.EntityBat)((net.minecraft.entity.passive.EntityBat)body).setIsBatHanging(false);
        e.setCanceled(true);GlStateManager.pushMatrix();try{Minecraft.getMinecraft().getRenderManager().renderEntity(body,e.getX(),e.getY(),e.getZ(),p.rotationYaw,e.getPartialRenderTick(),false);}catch(RuntimeException ex){FAILED.add(form.type());e.setCanceled(false);org.apache.logging.log4j.LogManager.getLogger("PocketMorph").warn("Unsupported body renderer: "+form.type(),ex);}finally{GlStateManager.popMatrix();}
    }
    @SubscribeEvent public void hand(RenderHandEvent e){Minecraft mc=Minecraft.getMinecraft();if(mc.player!=null&&BODIES.containsKey(mc.player.getUniqueID())&&mc.player.getHeldItemMainhand().isEmpty()&&mc.player.getHeldItemOffhand().isEmpty())e.setCanceled(true);}
    @SubscribeEvent public void hud(RenderGameOverlayEvent.Post e){if(e.getType()!=RenderGameOverlayEvent.ElementType.ALL)return;Minecraft mc=Minecraft.getMinecraft();if(mc.player==null||mc.gameSettings.hideGUI)return;NativeForm f=BODIES.get(mc.player.getUniqueID());if(f==null)return;
        String a=NativeMorphPowers.action(f);int y=e.getResolution().getScaledHeight()-68;
        mc.fontRenderer.drawStringWithShadow(f.name()+" ["+catalog.getDisplayName()+"]",8,y,0xF2CE77);
        if(!a.isEmpty()){long left=Math.max(0,NativeMorph.state(mc.player).getLong("cooldown")-mc.world.getTotalWorldTime());String text=action.getDisplayName()+" — "+I18n.translateToLocal("pocketmod.morph.action."+a)+(left>0?" ("+String.format(java.util.Locale.ROOT,"%.1f",left/20.0)+"s)":"");mc.fontRenderer.drawStringWithShadow(text,8,y+12,left>0?0xAAAAAA:0xAAEEAA);}
    }
}
