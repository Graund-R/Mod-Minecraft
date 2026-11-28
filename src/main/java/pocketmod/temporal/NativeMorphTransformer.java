package pocketmod.temporal;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Preserve small/large body collision during vanilla movement, on both physical sides. */
public final class NativeMorphTransformer implements IClassTransformer,Opcodes {
    public byte[] transform(String name,String mapped,byte[] bytes){
        if(bytes==null||!"net.minecraft.entity.player.EntityPlayer".equals(mapped))return bytes;
        ClassNode c=new ClassNode();new ClassReader(bytes).accept(c,0);boolean changed=false,srg=false;
        for(MethodNode m:c.methods){
            if((!m.name.equals("updateSize")&&!m.name.equals("func_184808_cD"))||!m.desc.equals("()V"))continue;
            srg=m.name.equals("func_184808_cD");
            boolean done=false;for(AbstractInsnNode i:m.instructions.toArray())if(i instanceof MethodInsnNode&&((MethodInsnNode)i).owner.equals("pocketmod/NativeMorph"))done=true;
            if(done)return bytes;
            LabelNode normal=new LabelNode();InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new MethodInsnNode(INVOKESTATIC,"pocketmod/NativeMorph","keepDimensions","(Ljava/lang/Object;)Z",false));code.add(new JumpInsnNode(IFEQ,normal));code.add(new InsnNode(RETURN));code.add(normal);code.add(new FrameNode(F_SAME,0,null,0,null));m.instructions.insert(code);changed=true;
        }
        if(!changed)throw new IllegalStateException("Pocket native morph: player size hook missing");
        for(MethodNode method:c.methods){
            if((method.name.equals("getItemStackFromSlot")||method.name.equals("func_184582_a"))&&method.desc.equals("(Lnet/minecraft/inventory/EntityEquipmentSlot;)Lnet/minecraft/item/ItemStack;")){
                LabelNode normal=new LabelNode();InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new VarInsnNode(ALOAD,1));code.add(new MethodInsnNode(INVOKESTATIC,"pocketmod/PossessionSystem","slotHook","(Ljava/lang/Object;Ljava/lang/Object;)Lnet/minecraft/item/ItemStack;",false));code.add(new InsnNode(DUP));code.add(new JumpInsnNode(IFNULL,normal));code.add(new InsnNode(ARETURN));code.add(normal);code.add(new FrameNode(F_SAME1,0,null,1,new Object[]{"net/minecraft/item/ItemStack"}));code.add(new InsnNode(POP));method.instructions.insert(code);
            }
            if((method.name.equals("damageArmor")||method.name.equals("func_70675_k"))&&method.desc.equals("(F)V")){
                LabelNode normal=new LabelNode();InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new VarInsnNode(FLOAD,1));code.add(new MethodInsnNode(INVOKESTATIC,"pocketmod/PossessionSystem","damageArmor","(Ljava/lang/Object;F)Z",false));code.add(new JumpInsnNode(IFEQ,normal));code.add(new InsnNode(RETURN));code.add(normal);code.add(new FrameNode(F_SAME,0,null,0,null));method.instructions.insert(code);
            }
            if((method.name.equals("getArmorInventoryList")||method.name.equals("func_184193_aE"))&&method.desc.equals("()Ljava/lang/Iterable;")){
                LabelNode normal=new LabelNode();InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new MethodInsnNode(INVOKESTATIC,"pocketmod/PossessionSystem","armorHook","(Ljava/lang/Object;)Ljava/lang/Iterable;",false));code.add(new InsnNode(DUP));code.add(new JumpInsnNode(IFNULL,normal));code.add(new InsnNode(ARETURN));code.add(normal);code.add(new FrameNode(F_SAME1,0,null,1,new Object[]{"java/lang/Iterable"}));code.add(new InsnNode(POP));method.instructions.insert(code);
            }
        }
        String creature=srg?"func_70668_bt":"getCreatureAttribute",desc="()Lnet/minecraft/entity/EnumCreatureAttribute;";
        boolean existing=false;for(MethodNode method:c.methods)if(method.name.equals(creature)&&method.desc.equals(desc))existing=true;
        if(!existing){
            MethodNode method=new MethodNode(ACC_PUBLIC,creature,desc,null,null);LabelNode human=new LabelNode();InsnList code=method.instructions;
            code.add(new VarInsnNode(ALOAD,0));code.add(new MethodInsnNode(INVOKESTATIC,"pocketmod/NativeMorph","creature","(Ljava/lang/Object;)Lnet/minecraft/entity/EnumCreatureAttribute;",false));code.add(new InsnNode(DUP));code.add(new JumpInsnNode(IFNULL,human));code.add(new InsnNode(ARETURN));code.add(human);code.add(new FrameNode(F_SAME1,0,null,1,new Object[]{"net/minecraft/entity/EnumCreatureAttribute"}));code.add(new InsnNode(POP));code.add(new VarInsnNode(ALOAD,0));code.add(new MethodInsnNode(INVOKESPECIAL,c.superName,creature,desc,false));code.add(new InsnNode(ARETURN));c.methods.add(method);
        }
        ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(out);return out.toByteArray();
    }
}
