package gg.drak.opendonut.build;

import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Injects per-world RTP allow checks into obfuscated {@code startRTP}.
 */
public final class RtpClassPatcher {
   private static final String RTP_GUI_CLASS = "skido/o0Ko0oOK.class";
   private static final String POLICY = "gg/drak/opendonut/rtp/RtpWorldPolicy";
   private static final Set<String> TARGETS = Set.of(RTP_GUI_CLASS);

   private RtpClassPatcher() {
   }

   public static Set<String> targetEntries() {
      return TARGETS;
   }

   public static byte[] maybePatch(String entryName, byte[] classBytes) {
      return TARGETS.contains(entryName) ? patchClass(classBytes) : classBytes;
   }

   private static byte[] patchClass(byte[] classBytes) {
      ClassReader reader = new ClassReader(classBytes);
      ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS) {
         @Override
         protected String getCommonSuperClass(String type1, String type2) {
            return "java/lang/Object";
         }
      };

      reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
         @Override
         public MethodVisitor visitMethod(
            int access, String name, String descriptor, String signature, String[] exceptions
         ) {
            MethodVisitor mv = super.visitMethod(access, name, descriptor, signature, exceptions);
            if ("startRTP".equals(name)
               && "(Lorg/bukkit/entity/Player;Lorg/bukkit/World;)V".equals(descriptor)) {
               return new GuardMethodVisitor(mv);
            }
            return mv;
         }
      }, 0);

      return writer.toByteArray();
   }

   private static final class GuardMethodVisitor extends MethodVisitor {
      private boolean injected;

      private GuardMethodVisitor(MethodVisitor mv) {
         super(Opcodes.ASM9, mv);
      }

      @Override
      public void visitCode() {
         super.visitCode();
         if (injected) {
            return;
         }
         injected = true;

         Label continueLabel = new Label();
         mv.visitVarInsn(Opcodes.ALOAD, 0);
         mv.visitVarInsn(Opcodes.ALOAD, 1);
         mv.visitMethodInsn(
            Opcodes.INVOKESTATIC,
            POLICY,
            "allowOrDeny",
            "(Lorg/bukkit/entity/Player;Lorg/bukkit/World;)Z",
            false
         );
         mv.visitJumpInsn(Opcodes.IFNE, continueLabel);
         mv.visitInsn(Opcodes.RETURN);
         mv.visitLabel(continueLabel);
         mv.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
      }
   }
}
