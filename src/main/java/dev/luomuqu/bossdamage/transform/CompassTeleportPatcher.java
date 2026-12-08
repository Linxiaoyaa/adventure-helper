package dev.luomuqu.bossdamage.transform;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

public final class CompassTeleportPatcher {
    public static final String HOOK = "dev/luomuqu/bossdamage/compass/CompassTeleportHooks";
    public static final String DESCRIPTOR = "(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/world/entity/player/Player;)Z";
    private CompassTeleportPatcher() {}

    public static boolean supports(ClassNode node) {
        return node.methods.stream().anyMatch(CompassTeleportPatcher::isPermissionMethod);
    }

    private static boolean isPermissionMethod(MethodNode method) {
        return method.name.equals("canTeleport") && method.desc.equals(DESCRIPTOR)
                && (method.access & Opcodes.ACC_STATIC) != 0
                && (method.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) == 0;
    }

    public static int patch(ClassNode node) {
        int patched = 0;
        for (MethodNode method : node.methods) {
            if (!isPermissionMethod(method)) continue;
            boolean present = false;
            for (AbstractInsnNode insn : method.instructions) {
                if (insn instanceof MethodInsnNode call && call.owner.equals(HOOK)) present = true;
            }
            if (present) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn.getOpcode() != Opcodes.IRETURN) continue;
                InsnList extension = new InsnList();
                extension.add(new VarInsnNode(Opcodes.ALOAD, 0));
                extension.add(new VarInsnNode(Opcodes.ALOAD, 1));
                extension.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "canTeleport",
                        "(ZLnet/minecraft/server/MinecraftServer;Lnet/minecraft/world/entity/player/Player;)Z", false));
                method.instructions.insertBefore(insn, extension);
            }
            method.maxStack += 2;
            patched++;
        }
        return patched;
    }
}
