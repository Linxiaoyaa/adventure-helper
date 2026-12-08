package dev.luomuqu.bossdamage.transform;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import java.util.Locale;
import java.util.Set;

/** Branch-free entry instrumentation; existing frames, returns, side effects and amounts are retained. */
public final class DamagePatcher {
    public static final String HOOK = "dev/luomuqu/bossdamage/DamageHooks";
    private static final String SOURCE = "Lnet/minecraft/world/damagesource/DamageSource;";
    private static final Set<String> ENTRIES = Set.of("hurt", "m_6469_", "isInvulnerableTo", "m_6673_",
            "m_31120_", "m_31161_", "attackEntityFromPart");
    private DamagePatcher() {}

    public static int sourceSlot(MethodNode method) {
        if ((method.access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0
                || !ENTRIES.contains(method.name) || Type.getReturnType(method.desc).getSort() != Type.BOOLEAN) return -1;
        int slot = 1;
        for (Type arg : Type.getArgumentTypes(method.desc)) {
            if (arg.getDescriptor().equals(SOURCE)) return slot;
            slot += arg.getSize();
        }
        return -1;
    }

    public static int patch(ClassNode target) {
        int patched = 0;
        for (MethodNode method : target.methods) {
            int source = sourceSlot(method);
            if (source < 0 || alreadyPatched(method)) continue;
            InsnList entry = new InsnList();
            entry.add(new VarInsnNode(Opcodes.ALOAD, 0));
            entry.add(new VarInsnNode(Opcodes.ALOAD, source));
            entry.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "normalize", "(Ljava/lang/Object;" + SOURCE + ")" + SOURCE, false));
            entry.add(new VarInsnNode(Opcodes.ASTORE, source));
            if (isAttack(method)) {
                entry.add(new VarInsnNode(Opcodes.ALOAD, 0));
                entry.add(new VarInsnNode(Opcodes.ALOAD, source));
                entry.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "reportAttack", "(Ljava/lang/Object;" + SOURCE + ")V", false));
            }
            method.instructions.insert(entry);
            method.maxStack = Math.max(method.maxStack, 2);
            if (target.name.startsWith("com/github/L_Ender/cataclysm/")) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (insn instanceof FieldInsnNode field && (field.getOpcode() == Opcodes.GETSTATIC || field.getOpcode() == Opcodes.GETFIELD)
                            && field.desc.equals("D") && field.owner.contains("/cataclysm/config/")
                            && (field.name.toLowerCase(Locale.ROOT).contains("longrangelimit") || field.name.equals("rangeCap"))) {
                        InsnList limit = new InsnList();
                        limit.add(new VarInsnNode(Opcodes.ALOAD, 0));
                        limit.add(new VarInsnNode(Opcodes.ALOAD, source));
                        limit.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "rangeLimit", "(DLjava/lang/Object;" + SOURCE + ")D", false));
                        method.instructions.insert(field, limit);
                        // Original double may be above an already nonempty stack (e.g. limit * limit).
                        method.maxStack += 2;
                    }
                }
            }
            patched++;
        }
        return patched;
    }

    public static boolean isAttack(MethodNode method) {
        if (sourceSlot(method) < 0 || method.name.equals("isInvulnerableTo") || method.name.equals("m_6673_")) return false;
        for (Type arg : Type.getArgumentTypes(method.desc)) if (arg.getSort() == Type.FLOAT) return true;
        return false;
    }

    private static boolean alreadyPatched(MethodNode method) {
        for (AbstractInsnNode node : method.instructions) {
            if (node instanceof MethodInsnNode call && call.owner.equals(HOOK) && call.name.equals("normalize")) return true;
        }
        return false;
    }
}
