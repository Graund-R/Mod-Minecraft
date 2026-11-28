package pocketmod;
import java.util.UUID;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
/** Body updates travel only on change/tracking; collections only to their owner. */
public final class NativeMorphMessage implements IMessage {
    public UUID player;public String kind;public NBTTagCompound data;
    public NativeMorphMessage(){}
    public NativeMorphMessage(UUID p,NBTTagCompound d,String k){player=p;data=d.copy();kind=k;}
    public void toBytes(ByteBuf b){b.writeLong(player.getMostSignificantBits());b.writeLong(player.getLeastSignificantBits());ByteBufUtils.writeUTF8String(b,kind);ByteBufUtils.writeTag(b,data);}
    public void fromBytes(ByteBuf b){player=new UUID(b.readLong(),b.readLong());kind=ByteBufUtils.readUTF8String(b);data=ByteBufUtils.readTag(b);}
}
