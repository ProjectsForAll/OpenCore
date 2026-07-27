package gg.drak.opendonut.build;

import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Rewrites Billford NMS {@code Class.getField(name); Field.get(null)} sequences in {@code init}
 * to {@code BillfordNmsCompat.getStatic(type, name)} for Paper 26.2+.
 *
 * <p>Original pattern:
 * <pre>
 *   Class.getField(name) -> Field
 *   astore fieldLocal
 *   aconst_null
 *   astore nullLocal
 *   aload fieldLocal
 *   aload nullLocal
 *   Field.get(null) -> value
 * </pre>
 *
 * <p>Must recompute stack map frames: the rewrite changes locals from {@code Field} to
 * {@code Object}, and stale frames cause {@link VerifyError} (disabling OpenDonut).
 */
public final class BillfordClassPatcher {
   private static final String TARGET = "skido/o0KKKoOoOK.class";
   private static final String COMPAT = "gg/drak/opendonut/billford/BillfordNmsCompat";

   private BillfordClassPatcher() {
   }

   public static Set<String> targetEntries() {
      return Set.of(TARGET);
   }

   public static byte[] maybePatch(String entryName, byte[] classBytes) {
      return TARGET.equals(entryName) ? patchClass(classBytes) : classBytes;
   }

   private static byte[] patchClass(byte[] classBytes) {
      ClassReader reader = new ClassReader(classBytes);
      // COMPUTE_FRAMES is required: getStatic returns Object where getField returned Field.
      ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
         @Override
         protected String getCommonSuperClass(String type1, String type2) {
            if (type1 == null || type2 == null) {
               return "java/lang/Object";
            }
            if (type1.equals(type2)) {
               return type1;
            }
            return "java/lang/Object";
         }
      };

      reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
         @Override
         public MethodVisitor visitMethod(
            int access, String name, String descriptor, String signature, String[] exceptions
         ) {
            MethodVisitor mv = super.visitMethod(access, name, descriptor, signature, exceptions);
            if (!"init".equals(name) || !"()V".equals(descriptor)) {
               return mv;
            }
            return new InitGetStaticVisitor(mv);
         }
      }, ClassReader.EXPAND_FRAMES);

      return writer.toByteArray();
   }

   private static final class InitGetStaticVisitor extends MethodVisitor {
      private enum Phase {
         NORMAL,
         EXPECT_ASTORE_VALUE,
         EXPECT_ACONST_NULL,
         EXPECT_ASTORE_NULL,
         EXPECT_ALOAD_VALUE,
         EXPECT_ALOAD_NULL,
         EXPECT_FIELD_GET
      }

      private Phase phase = Phase.NORMAL;
      private int valueLocal = -1;
      private int nullLocal = -1;

      private InitGetStaticVisitor(MethodVisitor mv) {
         super(Opcodes.ASM9, mv);
      }

      @Override
      public void visitMethodInsn(
         int opcode, String owner, String name, String descriptor, boolean isInterface
      ) {
         if (opcode == Opcodes.INVOKEVIRTUAL
            && "java/lang/Class".equals(owner)
            && "getField".equals(name)
            && "(Ljava/lang/String;)Ljava/lang/reflect/Field;".equals(descriptor)) {
            super.visitMethodInsn(
               Opcodes.INVOKESTATIC,
               COMPAT,
               "getStatic",
               "(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Object;",
               false
            );
            this.phase = Phase.EXPECT_ASTORE_VALUE;
            return;
         }

         if (this.phase == Phase.EXPECT_FIELD_GET
            && opcode == Opcodes.INVOKEVIRTUAL
            && "java/lang/reflect/Field".equals(owner)
            && "get".equals(name)
            && "(Ljava/lang/Object;)Ljava/lang/Object;".equals(descriptor)) {
            // Value already on stack from ALOAD valueLocal.
            this.phase = Phase.NORMAL;
            this.valueLocal = -1;
            this.nullLocal = -1;
            return;
         }

         this.failSequence();
         super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
      }

      @Override
      public void visitVarInsn(int opcode, int varIndex) {
         if (this.phase == Phase.EXPECT_ASTORE_VALUE && opcode == Opcodes.ASTORE) {
            this.valueLocal = varIndex;
            super.visitVarInsn(opcode, varIndex);
            this.phase = Phase.EXPECT_ACONST_NULL;
            return;
         }

         if (this.phase == Phase.EXPECT_ASTORE_NULL && opcode == Opcodes.ASTORE) {
            this.nullLocal = varIndex;
            // Skip storing null.
            this.phase = Phase.EXPECT_ALOAD_VALUE;
            return;
         }

         if (this.phase == Phase.EXPECT_ALOAD_VALUE
            && opcode == Opcodes.ALOAD
            && varIndex == this.valueLocal) {
            super.visitVarInsn(Opcodes.ALOAD, this.valueLocal);
            this.phase = Phase.EXPECT_ALOAD_NULL;
            return;
         }

         if (this.phase == Phase.EXPECT_ALOAD_NULL
            && opcode == Opcodes.ALOAD
            && varIndex == this.nullLocal) {
            // Skip loading null receiver.
            this.phase = Phase.EXPECT_FIELD_GET;
            return;
         }

         this.failSequence();
         super.visitVarInsn(opcode, varIndex);
      }

      @Override
      public void visitInsn(int opcode) {
         if (this.phase == Phase.EXPECT_ACONST_NULL && opcode == Opcodes.ACONST_NULL) {
            // Skip pushing null.
            this.phase = Phase.EXPECT_ASTORE_NULL;
            return;
         }

         this.failSequence();
         super.visitInsn(opcode);
      }

      private void failSequence() {
         if (this.phase != Phase.NORMAL) {
            this.phase = Phase.NORMAL;
            this.valueLocal = -1;
            this.nullLocal = -1;
         }
      }
   }
}
