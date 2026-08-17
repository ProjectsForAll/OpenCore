package gg.drak.opendonut.build;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Injects shop-first sell pricing and worth policy guards into obfuscated sell/worth classes.
 */
public final class WorthClassPatcher {
   private static final String PRICE_CLASS = "skido/Ko0o0KoOoOK.class";
   private static final String LORE_CLASS = "skido/oOo0oOoOoOK$K.class";
   private static final String POLICY = "gg/drak/opendonut/worth/WorthItemPolicy";
   private static final Set<String> TARGETS = Set.of(PRICE_CLASS, LORE_CLASS);

   private WorthClassPatcher() {
   }

   public static Set<String> targetEntries() {
      return TARGETS;
   }

   public static byte[] maybePatch(String entryName, byte[] classBytes) {
      return TARGETS.contains(entryName) ? patchClass(entryName, classBytes) : classBytes;
   }

   public static void patchJar(Path inputJar, Path outputJar) throws IOException {
      Files.createDirectories(outputJar.getParent());
      try (ZipFile zip = new ZipFile(inputJar.toFile());
           ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(outputJar))) {
         var entries = zip.entries();
         while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            out.putNextEntry(new ZipEntry(entry.getName()));
            try (InputStream in = zip.getInputStream(entry)) {
               if (TARGETS.contains(entry.getName())) {
                  out.write(maybePatch(entry.getName(), in.readAllBytes()));
               } else {
                  in.transferTo(out);
               }
            }
            out.closeEntry();
         }
      }
   }

   private static byte[] patchClass(String entryName, byte[] classBytes) {
      ClassReader reader = new ClassReader(classBytes);
      // The injected guards add branch targets before the original method body.
      // Recompute stack-map frames as well as max stack, otherwise Java 25/Paper
      // can reject the class with VerifyError during a PlugMan reload.
      ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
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
            if (PRICE_CLASS.equals(entryName)
               && "getPrice".equals(name)
               && "(Lorg/bukkit/inventory/ItemStack;)Ljava/lang/Double;".equals(descriptor)) {
               return new PriceMethodVisitor(mv, 1);
            }
            if (LORE_CLASS.equals(entryName)
               && "addWorthLore".equals(name)
               && "(Ljava/lang/Object;)Ljava/lang/Object;".equals(descriptor)) {
               return new GuardMethodVisitor(
                  mv,
                  "(Ljava/lang/Object;)Z",
                  "shouldApplyWorthLore",
                  1
               );
            }
            return mv;
         }
      }, ClassReader.EXPAND_FRAMES);

      return writer.toByteArray();
   }

   /**
    * Shop sell price first, then the metadata/filler guard, then {@code itemprices.yml}.
    */
   private static final class PriceMethodVisitor extends MethodVisitor {
      private final int itemSlot;
      private boolean injected;

      private PriceMethodVisitor(MethodVisitor mv, int itemSlot) {
         super(Opcodes.ASM9, mv);
         this.itemSlot = itemSlot;
      }

      @Override
      public void visitCode() {
         super.visitCode();
         if (injected) {
            return;
         }
         injected = true;

         Label afterShop = new Label();
         mv.visitVarInsn(Opcodes.ALOAD, itemSlot);
         mv.visitMethodInsn(
            Opcodes.INVOKESTATIC,
            POLICY,
            "shopSellPrice",
            "(Lorg/bukkit/inventory/ItemStack;)Ljava/lang/Double;",
            false
         );
         mv.visitInsn(Opcodes.DUP);
         mv.visitJumpInsn(Opcodes.IFNULL, afterShop);
         mv.visitInsn(Opcodes.ARETURN);
         mv.visitLabel(afterShop);
         mv.visitInsn(Opcodes.POP);

         Label continueLabel = new Label();
         mv.visitVarInsn(Opcodes.ALOAD, itemSlot);
         mv.visitMethodInsn(
            Opcodes.INVOKESTATIC,
            POLICY,
            "shouldPriceItem",
            "(Lorg/bukkit/inventory/ItemStack;)Z",
            false
         );
         mv.visitJumpInsn(Opcodes.IFNE, continueLabel);
         mv.visitInsn(Opcodes.ACONST_NULL);
         mv.visitInsn(Opcodes.ARETURN);
         mv.visitLabel(continueLabel);
      }
   }

   private static final class GuardMethodVisitor extends MethodVisitor {
      private final String guardDescriptor;
      private final String guardName;
      private final int itemSlot;
      private boolean injected;

      private GuardMethodVisitor(MethodVisitor mv, String guardDescriptor, String guardName, int itemSlot) {
         super(Opcodes.ASM9, mv);
         this.guardDescriptor = guardDescriptor;
         this.guardName = guardName;
         this.itemSlot = itemSlot;
      }

      @Override
      public void visitCode() {
         super.visitCode();
         if (injected) {
            return;
         }
         injected = true;

         Label continueLabel = new Label();
         mv.visitVarInsn(Opcodes.ALOAD, itemSlot);
         mv.visitMethodInsn(
            Opcodes.INVOKESTATIC,
            POLICY,
            guardName,
            guardDescriptor,
            false
         );
         mv.visitJumpInsn(Opcodes.IFNE, continueLabel);
         mv.visitInsn(Opcodes.ACONST_NULL);
         mv.visitInsn(Opcodes.ARETURN);
         mv.visitLabel(continueLabel);
         // Branch targets require an explicit stackmap frame under Java 7+ verification.
         mv.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
      }
   }
}
