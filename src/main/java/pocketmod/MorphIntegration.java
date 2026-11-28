package pocketmod;

import java.util.*;
import net.minecraft.entity.player.*;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.MinecraftForge;

/** Compatibility facade for Pocket Mod's ability gates; no external morph API is loaded. */
public final class MorphIntegration {
    private MorphIntegration(){}
    public static double morphCost(){return Math.max(0,PocketConfig.morphCost);}
    public static boolean isEnabled(){return PocketConfig.morphEnabled;}
    public static boolean isAvailable(){return true;}
    public static void register(){MinecraftForge.EVENT_BUS.register(new NativeMorph());}
    public static List<Object> getMorphs(EntityPlayer p){return new ArrayList<Object>(NativeMorph.forms(p));}
    public static Object getCurrentMorph(EntityPlayer p){return NativeMorph.current(p);}
    public static boolean isMorphed(EntityPlayer p){return p!=null&&(PossessionSystem.active(p)||!NativeMorph.state(p).getString("active").isEmpty());}
    public static String getMorphName(Object form){return form instanceof NativeForm?((NativeForm)form).name():"?";}
    public static boolean transform(EntityPlayerMP p,int index){List<NativeForm> forms=NativeMorph.forms(p);return index>=0&&index<forms.size()&&NativeMorph.transform(p,forms.get(index).key());}
    public static void quickToggle(EntityPlayerMP p){if(isMorphed(p)){demorph(p);return;}List<NativeForm> f=NativeMorph.forms(p);String last=NativeMorph.state(p).getString("last");if(last.isEmpty()&&!f.isEmpty())last=f.get(0).key();NativeMorph.transform(p,last);}
    public static void demorph(EntityPlayerMP p){NativeMorph.demorph(p);}
    public static void suppressAbilities(EntityPlayerMP p){
        Abilities.disableForMorph(p);if(!PossessionSystem.active(p))Spector.forceReturnIfActive(p);Flight.stop(p);if(!PossessionSystem.active(p))Thermal.disable(p);Shield.off(p);SoftFall.disable(p);Dash.onTeleport(p);
    }
}
