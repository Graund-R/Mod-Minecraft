package pocketmod.temporal;

import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;

/** Analyze the actual Forge-patched player bytecode, as well as SRG-renamed production input. */
public final class NativeMorphBytecodeSmoke {
    public static void main(String[] args)throws Exception {
        try(JarFile jar=new JarFile(args[0])){
            java.io.InputStream in=jar.getInputStream(jar.getJarEntry("net/minecraft/entity/player/EntityPlayer.class"));java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] buffer=new byte[16384];int n;while((n=in.read(buffer))>0)out.write(buffer,0,n);byte[] original=out.toByteArray();
            for(boolean srg:new boolean[]{false,true}){
                ClassNode input=new ClassNode();new ClassReader(original).accept(input,0);if(srg)for(MethodNode m:input.methods){if(m.name.equals("updateSize"))m.name="func_184808_cD";else if(m.name.equals("damageArmor"))m.name="func_70675_k";else if(m.name.equals("getArmorInventoryList"))m.name="func_184193_aE";else if(m.name.equals("getItemStackFromSlot"))m.name="func_184582_a";}
                ClassWriter writer=new ClassWriter(0);input.accept(writer);byte[] patched=new NativeMorphTransformer().transform("net.minecraft.entity.player.EntityPlayer","net.minecraft.entity.player.EntityPlayer",writer.toByteArray());ClassNode result=new ClassNode();new ClassReader(patched).accept(result,0);int guards=0;
                for(MethodNode m:result.methods)if(m.name.equals(srg?"func_184808_cD":"updateSize")){
                    new Analyzer<BasicValue>(new BasicVerifier()).analyze(result.name,m);
                    for(AbstractInsnNode i:m.instructions.toArray())if(i instanceof MethodInsnNode&&((MethodInsnNode)i).owner.equals("pocketmod/NativeMorph"))guards++;
                }
                for(MethodNode m:result.methods)if(m.name.equals(srg?"func_70668_bt":"getCreatureAttribute"))new Analyzer<BasicValue>(new BasicVerifier()).analyze(result.name,m);
                int equipment=0;for(MethodNode m:result.methods){boolean hooked=false;for(AbstractInsnNode i:m.instructions.toArray())if(i instanceof MethodInsnNode&&((MethodInsnNode)i).owner.equals("pocketmod/PossessionSystem"))hooked=true;if(hooked){equipment++;new Analyzer<BasicValue>(new BasicVerifier()).analyze(result.name,m);}}
                if(equipment!=3)throw new AssertionError("borrowed equipment hooks missing "+srg);
                if(guards!=1)throw new AssertionError("real player size guard missing "+srg);
            }
        }
        System.out.println("Native morph bytecode: actual Forge player verified in MCP and SRG");
    }
}
