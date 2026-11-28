package pocketmod;

import java.io.IOException;
import java.util.*;
import org.lwjgl.input.Mouse;
import org.lwjgl.input.Keyboard;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.text.translation.I18n;
import net.minecraftforge.fml.relauncher.*;

/** One personal catalogue, with stable IDs independent of filtering and list order. */
@SideOnly(Side.CLIENT)
public final class MorphCatalogGui extends GuiScreen {
    private final EntityPlayer player;
    private GuiTextField search;
    private String query="",selected="",mod="*",category="*";
    private boolean favorites,reverse,confirmDelete;
    private int scroll,rows,left,listWidth;
    private List<NativeForm> visible=new ArrayList<>();
    private EntityLivingBase preview;private String previewKey="";private int version=-1;
    public MorphCatalogGui(EntityPlayer p){player=p;}
    private String tr(String k){return I18n.translateToLocal("pocketmod.morph."+k);}
    @Override public void initGui(){Keyboard.enableRepeatEvents(true);rows=Math.max(1,Math.min(12,(height-142)/20));left=12;listWidth=Math.max(120,width/2-20);search=new GuiTextField(0,fontRenderer,left,32,listWidth,18);search.setMaxStringLength(80);search.setText(query);rebuild();}
    private void rebuild(){
        visible.clear();for(NativeForm f:NativeMorph.forms(player))if((query.isEmpty()||(f.name()+" "+f.type()).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))&&(!favorites||f.data.getBoolean("favorite"))&&(mod.equals("*")||mod.equals(f.mod()))&&(category.equals("*")||category.equals(f.category())))visible.add(f);
        visible.sort(Comparator.comparing((NativeForm f)->f.name().toLowerCase(Locale.ROOT)).thenComparing(NativeForm::key));if(reverse)Collections.reverse(visible);
        if(visible.stream().noneMatch(f->f.key().equals(selected)))selected=visible.isEmpty()?"":visible.get(0).key();
        scroll=Math.max(0,Math.min(scroll,Math.max(0,visible.size()-rows)));buttonList.clear();
        buttonList.add(new GuiButton(1,left,55,64,18,favorites?"★":"☆"));buttonList.add(new GuiButton(2,left+68,55,64,18,reverse?"Z–A":"A–Z"));
        buttonList.add(new GuiButton(3,left+136,55,Math.max(62,listWidth-136),18,mod.equals("*")?tr("allmods"):mod));
        buttonList.add(new GuiButton(4,left,77,listWidth,18,tr("type."+category)));
        for(int i=0;i<rows&&scroll+i<visible.size();i++){NativeForm f=visible.get(scroll+i);String n=(f.key().equals(selected)?"> ":"")+(f.data.getBoolean("favorite")?"★ ":"")+f.name();buttonList.add(new GuiButton(100+i,left,100+20*i,listWidth,18,fontRenderer.trimStringToWidth(n,listWidth-10)));}
        int bottom=height-28;int w=Math.max(56,(width-36)/5);
        String[] labels={tr("apply"),tr("human"),tr("favorite"),confirmDelete?tr("confirm"):tr("delete"),tr("close")};
        for(int i=0;i<5;i++){GuiButton b=new GuiButton(10+i,8+i*(w+4),bottom,w,20,labels[i]);b.enabled=i==1||i==4||!selected.isEmpty();if(i==0&&PossessionSystem.active(player))b.enabled=false;buttonList.add(b);}
        if(!selected.equals(previewKey)){preview=null;previewKey=selected;if(!selected.isEmpty()&&!NativeMorphClient.PREVIEWS.containsKey(selected))NativeMorphClient.send(6,selected);}
    }
    @Override public void updateScreen(){search.updateCursorCounter();int v=NativeMorph.state(player).getTagList("forms",10).toString().hashCode();if(version!=v){version=v;rebuild();}}
    @Override public void drawScreen(int x,int y,float partial){drawDefaultBackground();drawCenteredString(fontRenderer,tr("title"),width/2,12,0xF2CE77);search.drawTextBox();
        NativeForm f=NativeMorph.find(player,selected);int px=width*3/4;
        if(f==null)drawCenteredString(fontRenderer,tr("empty"),width*3/4,height/2,0xAAAAAA);
        else {
            NativeForm full=NativeMorphClient.PREVIEWS.get(selected);if(preview==null&&full!=null)preview=NativeMorphClient.model(full);
            if(preview!=null){int size=(int)Math.max(5,Math.min(50,(height*.34)/Math.max(preview.height,preview.width)));try{GuiInventory.drawEntityOnScreen(px,Math.max(100,height/2-2),size,px-x,height/2-y,preview);}catch(RuntimeException ex){preview=null;}}
            int ty=Math.max(112,height/2+12);drawCenteredString(fontRenderer,fontRenderer.trimStringToWidth(f.name(),width/2-20),px,ty,0xFFFFFF);
            drawCenteredString(fontRenderer,fontRenderer.trimStringToWidth(f.type(),width/2-20),px,ty+12,0x999999);
            fontRenderer.drawSplitString(tr("stats")+": "+(int)f.stat("health",20)+" HP | "+(int)f.stat("damage",1)+" ATK | "+(int)f.data.getDouble("armor")+" ARM",width/2+6,ty+26,width/2-14,0xBBBBBB);
            StringBuilder passive=new StringBuilder();for(String p:NativeMorphPowers.passives(f)){if(passive.length()>0)passive.append(", ");passive.append(tr("passive."+p));}
            fontRenderer.drawSplitString(passive.toString(),width/2+6,ty+48,width/2-14,0x9ABCCB);
            String action=NativeMorphPowers.action(f);if(!action.isEmpty())fontRenderer.drawSplitString(NativeMorphClient.action.getDisplayName()+": "+tr("action."+action)+" / "+NativeMorphPowers.cooldown(f)/20+"s",width/2+6,height-66,width/2-14,0xAAEEAA);
        }
        drawString(fontRenderer,tr("cost")+": "+(int)MorphIntegration.morphCost()+" | "+tr("count")+": "+visible.size(),left,height-44,0xAAAAAA);super.drawScreen(x,y,partial);
    }
    @Override protected void keyTyped(char c,int code)throws IOException{if(code==Keyboard.KEY_ESCAPE){mc.displayGuiScreen(null);return;}if(search.textboxKeyTyped(c,code)){query=search.getText();scroll=0;confirmDelete=false;rebuild();}else super.keyTyped(c,code);}
    @Override protected void mouseClicked(int x,int y,int button)throws IOException{search.mouseClicked(x,y,button);super.mouseClicked(x,y,button);}
    @Override public void handleMouseInput()throws IOException{super.handleMouseInput();int wheel=Mouse.getEventDWheel();if(wheel!=0){scroll+=wheel>0?-1:1;rebuild();}}
    @Override protected void actionPerformed(GuiButton b){
        if(b.id>=100){int i=scroll+b.id-100;if(i<visible.size()){selected=visible.get(i).key();confirmDelete=false;}rebuild();return;}
        if(b.id==1)favorites=!favorites;if(b.id==2)reverse=!reverse;
        if(b.id==3){TreeSet<String> mods=new TreeSet<>();mods.add("*");for(NativeForm f:NativeMorph.forms(player))mods.add(f.mod());List<String> all=new ArrayList<>(mods);mod=all.get((all.indexOf(mod)+1)%all.size());}
        if(b.id==4){List<String> all=Arrays.asList("*","animal","hostile","other");category=all.get((all.indexOf(category)+1)%all.size());}
        if(b.id==10){NativeMorphClient.send(0,selected);mc.displayGuiScreen(null);return;}
        if(b.id==11){NativeMorphClient.send(1,"");mc.displayGuiScreen(null);return;}
        if(b.id==12)NativeMorphClient.send(3,selected);
        if(b.id==13){if(confirmDelete){NativeMorphClient.send(2,selected);confirmDelete=false;}else confirmDelete=true;}
        if(b.id==14){mc.displayGuiScreen(null);return;}rebuild();
    }
    @Override public boolean doesGuiPauseGame(){return true;}
    @Override public void onGuiClosed(){Keyboard.enableRepeatEvents(false);}
}
