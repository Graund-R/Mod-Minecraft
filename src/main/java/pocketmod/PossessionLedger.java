package pocketmod;

import java.util.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.*;
import net.minecraft.world.storage.*;

/** World authority for exclusive carrier ownership, plus release/death tombstones. */
public final class PossessionLedger extends WorldSavedData {
    private static final String KEY="pocket_possessions_v1";
    private NBTTagCompound records=new NBTTagCompound();
    public PossessionLedger(){super(KEY);}
    public PossessionLedger(String name){super(name);}
    public static PossessionLedger get(World world){
        World root=world;
        if(world.getMinecraftServer()!=null&&world.getMinecraftServer().getWorld(0)!=null)root=world.getMinecraftServer().getWorld(0);
        MapStorage storage=root.getMapStorage();
        PossessionLedger data=(PossessionLedger)storage.getOrLoadData(PossessionLedger.class,KEY);
        if(data==null){data=new PossessionLedger();storage.setData(KEY,data);}return data;
    }
    public NBTTagCompound record(UUID carrier){return records.hasKey(carrier.toString(),10)?records.getCompoundTag(carrier.toString()):null;}
    public NBTTagCompound held(UUID owner){for(String key:records.getKeySet()){NBTTagCompound r=records.getCompoundTag(key);if("held".equals(r.getString("status"))&&owner.toString().equals(r.getString("owner")))return r;}return null;}
    public void put(NBTTagCompound record){records.setTag(record.getString("carrier"),record);markDirty();}
    public boolean reserved(UUID carrier){NBTTagCompound r=record(carrier);return r!=null&&"held".equals(r.getString("status"));}
    public Collection<NBTTagCompound> pending(){List<NBTTagCompound> out=new ArrayList<>();for(String key:records.getKeySet()){NBTTagCompound r=records.getCompoundTag(key);if("release_pending".equals(r.getString("status")))out.add(r);}return out;}
    public void readFromNBT(NBTTagCompound n){records=n.getCompoundTag("records").copy();}
    public NBTTagCompound writeToNBT(NBTTagCompound n){n.setInteger("schema",1);n.setTag("records",records.copy());return n;}
}
